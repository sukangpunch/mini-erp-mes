package com.minierp.core.gameclock.support

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.exception.GameClockErrorCode.BOUNDARY_RUNNING
import com.minierp.core.gameclock.exception.GameClockErrorCode.CLOCK_CATCHING_UP
import com.minierp.core.gameclock.policy.GameTimeCalculator
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.global.exception.BusinessException
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * core 의 "지금". 게임 시계의 마지막 줄을 쥐고 실제 시간에 배속을 곱해 게임 시각을 낸다(CLK-01).
 * Clock 을 받는 코드는 고치지 않아도 게임 시각을 받는다. 실제 시각은 일이 실제로 언제 돌았는지 적을 때만 쓴다.
 * 시계를 바꾸는 것은 이 클래스뿐이다. 저장한 줄과 쥐고 있는 줄이 어긋나지 않게 바꾸는 메서드는 한 번에 하나만 돈다.
 * 바꾸는 동안 물은 지금도 바꾸기가 끝나기를 기다린다. 새 줄의 기준은 저장을 시작한 순간이라, 저장 중에 옛 줄로 답하면 끝난 뒤의 답보다 늦은 시각이 나간다.
 */
class GameClock(
    private val gameClockChangeService: GameClockChangeService,
    private val realClock: Clock,
    private val autoStart: Boolean,
    private val speed: Long,
    private val catchUpMonths: Long,
    private val catchUpSpeed: Long,
    private val startPaused: Boolean,
    // 처음 시작하는 게임 시각. 없으면 켤 때의 실제 시각에서 시작한다. 시험 서버는 늘 같은 시각에서 시작한다(RST-03)
    private val startAt: LocalDateTime? = null,
) : Clock() {

    @Volatile
    private var latest: GameClockChange? = null

    // 경비원이 경계의 일(기록 기다리기와 계획, 마감, 출하)을 도는 중인가. 메모리에만 두고 core 가 다시 켜지면 풀린다
    @Volatile
    private var atBoundary = false

    init {
        // 따라잡는 동안에는 멈출 수 없으므로 멈춘 채 시작하는 것과 함께 쓰지 않는다(CLK-02-3)
        require(!(startPaused && catchUpMonths > 0)) { "과거에서 따라잡게 하면서 멈춘 채 시작할 수 없다" }
    }

    override fun getZone(): ZoneId = realClock.zone

    // 공장의 시각은 한 시간대로만 센다
    override fun withZone(zone: ZoneId): Clock {
        require(zone == realClock.zone) { "게임 시계는 ${realClock.zone} 로만 센다: $zone" }
        return this
    }

    override fun instant(): Instant = now().atZone(realClock.zone).toInstant()

    @Synchronized
    fun now(): LocalDateTime = GameTimeCalculator.gameTimeAt(latest(), realNow())

    /** 실제 시각. 시각은 1000분의 1초까지만 적으므로 그 단위로 자른다. */
    fun realNow(): LocalDateTime = LocalDateTime.now(realClock).truncatedTo(ChronoUnit.MILLIS)

    /** 따라잡는 시계가 실제 시각에 닿았으면 닿은 순간부터 배속 1 이라고 적는다. 값이 같아 게임 시각은 튀지 않는다(CLK-02). */
    @Synchronized
    fun settleCatchUp(): Boolean {
        val meetsAt = GameTimeCalculator.meetsRealAt(latest()) ?: return false
        if (realNow() < meetsAt) return false
        latest = gameClockChangeService.record(ClockChangeType.SPEED, meetsAt, meetsAt, speed = 1)
        return true
    }

    /** 에이전트의 변경안이 승인을 기다리는 동안 멈춘다. 다시 갈 때의 배속은 그대로 둔다. */
    @Synchronized
    fun pause() {
        checkNotCatchingUp()
        check(!isPaused()) { "이미 멈춰 있다" }
        recordAtNow(ClockChangeType.PAUSE, latest().speed)
    }

    @Synchronized
    fun resume() {
        check(isPaused()) { "멈춰 있지 않다" }
        recordAtNow(ClockChangeType.RESUME, latest().speed)
    }

    /** 사람이 공장을 켠다. 이미 흐르고 있으면 시계를 바꾸지 않는다(CLK-09). */
    @Synchronized
    fun start(): GameClockStatusDto {
        checkNotAtBoundary()
        if (isPaused()) resume()
        return status()
    }

    /** 사람이 공장을 멈춘다. 이미 멈췄으면 시계를 바꾸지 않는다(CLK-09). */
    @Synchronized
    fun stop(): GameClockStatusDto {
        checkNotAtBoundary()
        // 실제 시각에 닿았는데 경비원이 아직 적지 않았으면 먼저 적는다. 닿은 뒤에는 멈출 수 있다
        settleCatchUp()
        if (latest().changeType == ClockChangeType.CATCH_UP) throw BusinessException(CLOCK_CATCHING_UP)
        if (!isPaused()) pause()
        return status()
    }

    /** 경계에서 기록이 다 들어오기를 기다리려고 흐르는 시계만 멈춘다(CNF-06). 멈췄으면 true 이고, 다시 켜는 것은 부른 쪽이다. */
    @Synchronized
    fun pauseIfRunning(): Boolean {
        // 사람이 멈춰 둔 시계는 사람이 켠다. 따라잡는 동안에는 멈추지 않는다(CLK-02-3)
        if (isPaused() || latest().changeType == ClockChangeType.CATCH_UP) return false
        pause()
        return true
    }

    /** 경계의 일이 도는 동안 사람이 시계를 켜고 멈추지 못하게 한다. 끝나면 부른 쪽이 endBoundary 로 푼다(CNF-03-3). */
    @Synchronized
    fun beginBoundary() {
        atBoundary = true
    }

    @Synchronized
    fun endBoundary() {
        atBoundary = false
    }

    fun isAtBoundary(): Boolean = atBoundary

    /** 처음 시각으로 되돌릴 수 있는가. 시작 시각을 정했고 따라잡지 않는 시계여야 한다(RST-03). 따라잡는 시계는 멈출 수 없다(CLK-02-3). */
    fun canRestart(): Boolean = startAt != null && catchUpMonths == 0L

    /**
     * 시계의 줄을 비운 뒤 처음 시작 시각에서 멈춘 줄을 적고 그 줄로 센다(RST-03-1). 옛 줄은 읽지 않는다.
     * 비우는 것은 부른 쪽(ResetFacade)이 먼저 한다. 시작 시각을 정하지 않은 환경에서는 되돌릴 곳이 없다.
     */
    @Synchronized
    fun restart(): GameClockStatusDto {
        val baseGame = checkNotNull(startAt) { "시작 시각을 정하지 않아 처음으로 되돌릴 수 없다" }
        latest = gameClockChangeService.record(ClockChangeType.PAUSE, realNow(), baseGame, speed)
        return status()
    }

    private fun checkNotAtBoundary() {
        if (atBoundary) throw BusinessException(BOUNDARY_RUNNING)
    }

    @Synchronized
    fun status(): GameClockStatusDto = GameClockStatusDto(now(), isPaused(), latest().speed)

    private fun isPaused(): Boolean = latest().changeType == ClockChangeType.PAUSE

    // 따라잡는 동안 멈추면 다시 간 줄이 실제 시각을 넘지 않는다는 규칙을 잃고 미래로 달려간다(CLK-02, 2026-12-03에 사용자가 정함)
    private fun checkNotCatchingUp() {
        check(latest().changeType != ClockChangeType.CATCH_UP) { "따라잡는 동안에는 멈추지 않는다" }
    }

    // 바꾼 순간의 게임 시각을 새 기준으로 적어 시각이 튀지 않게 한다
    private fun recordAtNow(
        changeType: ClockChangeType,
        speed: Long,
    ) {
        val realNow = realNow()
        latest = gameClockChangeService.record(changeType, realNow, GameTimeCalculator.gameTimeAt(latest(), realNow), speed)
    }

    // 처음 물을 때 저장한 마지막 줄을 읽는다. 다시 켜면 그 줄로 이어 간다(CLK-03)
    private fun latest(): GameClockChange = latest ?: synchronized(this) {
        latest ?: (gameClockChangeService.findLatest() ?: startFirstTime()).also { latest = it }
    }

    // 한 번도 시작하지 않았으면 정한 시작 시각(없으면 켤 때의 시각)에서 정한 배속으로 시작한다. 과거에서 따라잡게 했으면 따라잡으며 시작한다(CLK-02).
    // 멈춘 채 시작하게 했으면 같은 순간에 멈춘 줄을 이어 적고 사람이 켜기를 기다린다(CLK-09). 시계를 끈 환경(테스트)에서는 시작하지 않는다
    private fun startFirstTime(): GameClockChange {
        check(autoStart) { "게임 시계가 아직 시작되지 않았다. 시계를 끈 환경에서는 멈춘 시계를 끼운다" }
        val realNow = realNow()
        if (catchUpMonths > 0) {
            return gameClockChangeService.record(ClockChangeType.CATCH_UP, realNow, realNow.minusMonths(catchUpMonths), catchUpSpeed)
        }

        // 멈춘 채 시작하면 멈춘 줄 하나만 적는다. 두 줄로 나눠 적으면 그 사이에 죽었을 때 흐르는 시계로 다시 뜬다
        val changeType = if (startPaused) ClockChangeType.PAUSE else ClockChangeType.START
        return gameClockChangeService.record(changeType, realNow, startAt ?: realNow, speed)
    }
}
