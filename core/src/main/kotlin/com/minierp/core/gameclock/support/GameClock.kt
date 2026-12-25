package com.minierp.core.gameclock.support

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.exception.GameClockErrorCode.BOUNDARY_RUNNING
import com.minierp.core.gameclock.exception.GameClockErrorCode.CLOCK_CATCHING_UP
import com.minierp.core.gameclock.policy.GameTimeCalculator
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.global.exception.BusinessException
import org.slf4j.LoggerFactory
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
    // 시계를 붙잡는 손들(APV-10). 손을 채우는 빈이 시계를 쓰기도 하므로 물을 때 찾는다
    private val holds: () -> List<ClockHold> = { emptyList() },
) : Clock() {

    @Volatile
    private var latest: GameClockChange? = null

    // 사람이 공장을 켜 두기를 바라는가. 켜기와 확인은 바라는 것이고 멈추기는 바라지 않는 것이다. 붙잡는 손이 다 풀리면 이 값대로 다시 켠다.
    // 메모리에만 두고, 비어 있으면(다시 켠 core) 시계가 흐르는지로 본다. 그래서 멈춘 채 다시 켜진 core 는 사람이 켤 때까지 멈춰 있다
    @Volatile
    private var wantsRunning: Boolean? = null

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

    /** 시계를 멈춘다. 다시 갈 때의 배속은 그대로 둔다. */
    @Synchronized
    fun pause() {
        checkNotCatchingUp()
        check(!isPaused()) { "이미 멈춰 있다" }
        // 흐르던 시계를 사람 말고 다른 이가 멈추면 사람은 켜 두기를 바란 것이다. 멈추기 전에 적어 둔다
        wantsRunning = wantsRunning()
        recordAtNow(ClockChangeType.PAUSE, latest().speed)
    }

    @Synchronized
    fun resume() {
        check(isPaused()) { "멈춰 있지 않다" }
        recordAtNow(ClockChangeType.RESUME, latest().speed)
    }

    /** 사람이 공장을 켠다. 이미 흐르고 있으면 시계를 바꾸지 않는다(CLK-09). 붙잡는 손이 있으면 그 손의 오류로 거절한다(APV-10-2). */
    @Synchronized
    fun start(): GameClockStatusDto {
        checkNotAtBoundary()
        heldBy()?.let { throw it }
        wantsRunning = true
        if (isPaused()) resume()
        return status()
    }

    /** 사람이 공장을 멈춘다. 이미 멈췄으면 시계를 바꾸지 않는다(CLK-09). 붙잡는 손이 풀려도 사람이 켤 때까지 멈춰 있다. */
    @Synchronized
    fun stop(): GameClockStatusDto {
        checkNotAtBoundary()
        // 실제 시각에 닿았는데 경비원이 아직 적지 않았으면 먼저 적는다. 닿은 뒤에는 멈출 수 있다
        settleCatchUp()
        if (latest().changeType == ClockChangeType.CATCH_UP) throw BusinessException(CLOCK_CATCHING_UP)
        if (!isPaused()) pause()
        wantsRunning = false
        return status()
    }

    /** 계획이나 출하의 확인. 사람이 켠 것과 같지만, 붙잡는 손이 있으면 멈춘 채 두고 손이 풀릴 때 켠다(APV-10-3). */
    @Synchronized
    fun startWhenFree(): GameClockStatusDto {
        wantsRunning = true
        resumeIfFree()
        return status()
    }

    /**
     * 손 하나(변경안)가 시계를 붙잡는다. 흐르면 멈추고, 이미 멈췄으면 그대로 둔다(APV-10).
     * 따라잡는 시계는 멈출 수 없으므로 거절한다(CLK-02-3).
     */
    @Synchronized
    fun hold() {
        settleCatchUp()
        if (latest().changeType == ClockChangeType.CATCH_UP) throw BusinessException(CLOCK_CATCHING_UP)
        if (!isPaused()) pause()
    }

    /**
     * 붙잡는 손이 아직 있을 때만 붙잡는다. 손을 남긴 트랜잭션의 커밋 뒤에 부른다.
     * 손이 있는지 보는 것과 멈추는 것을 한 잠금 안에서 해야, 그 사이에 손이 풀려 시계를 켠 것을 다시 멈추지 않는다.
     */
    @Synchronized
    fun holdIfHeld() {
        // 손을 알아보지 못하면 멈춘다. 붙잡는 것이 없었다면 사람이 켜면 되지만, 있는데 흐르면 승인한 변경이 실행 실패가 된다
        val held = try {
            heldBy() != null
        } catch (e: RuntimeException) {
            log.warn("시계를 붙잡는 손을 알아보지 못해 멈춘다", e)
            true
        }
        if (held) hold()
    }

    /**
     * 붙잡던 것이 풀렸다(변경안이 끝남, 경계의 일이 끝남). 사람이 켜 두기를 바라고, 경계의 일이 돌지 않고, 붙잡는 손이 없을 때만 켠다(APV-10).
     */
    @Synchronized
    fun resumeIfFree() {
        if (!isPaused() || atBoundary || !wantsRunning() || heldBy() != null) return
        resume()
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
        // 되돌린 공장은 사람이 켠다(RST-03-1)
        wantsRunning = false
        return status()
    }

    private fun checkNotAtBoundary() {
        if (atBoundary) throw BusinessException(BOUNDARY_RUNNING)
    }

    private fun heldBy(): BusinessException? = holds().firstNotNullOfOrNull { it.heldBy() }

    private fun wantsRunning(): Boolean = wantsRunning ?: !isPaused()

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

    companion object {
        private val log = LoggerFactory.getLogger(GameClock::class.java)
    }
}
