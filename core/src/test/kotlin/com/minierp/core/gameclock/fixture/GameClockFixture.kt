package com.minierp.core.gameclock.fixture

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobRunStatus
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.domain.ScheduledJobRun
import com.minierp.core.gameclock.mapper.ScheduledJobRunMapper
import org.springframework.stereotype.Component
import java.time.LocalDateTime

/** 게임 시계와 경계 일의 기록을 읽고 지우는 준비 코드. 시계는 테스트가 GameClock 을 직접 만들어 쓴다. */
@Component
class GameClockFixture(
    private val mapper: GameClockFixtureMapper,
    private val scheduledJobRunMapper: ScheduledJobRunMapper,
) {

    /** 경계 일의 기록 전부. 경계의 시각, 일의 순서다. */
    fun 경계의_일들(): List<JobRunRow> = mapper.findJobRuns()

    /** 시계를 바꾼 줄의 종류를 적은 순서대로. */
    fun 시계의_종류들(): List<ClockChangeType> = mapper.findClockChangeTypes().map { ClockChangeType.valueOf(it) }

    /**
     * 시계를 바꾼 줄 하나를 테스트의 트랜잭션 안에 넣는다. 서비스로 넣으면 따로 커밋되고 시계가 바뀌었다는 신호가 나가,
     * 브로커에 붙은 테스트에서는 다른 스레드가 늦게 시계를 걸어 다음 테스트와 엉킨다.
     */
    fun 시계(
        changeType: ClockChangeType,
        baseReal: LocalDateTime,
        baseGame: LocalDateTime,
        speed: Long,
    ) {
        mapper.insertClockChange(changeType.name, baseReal, baseGame, speed)
    }

    /** 경계의 일 하나가 일을 해 두고 사람의 확인을 기다린다(CNF-01). */
    fun 확인을_기다리는_일(
        jobType: JobType,
        dueAt: LocalDateTime,
    ) {
        val realAt = LocalDateTime.of(2026, 12, 8, 23, 0)
        scheduledJobRunMapper.insertScheduledJobRun(
            ScheduledJobRun(scheduledJobRunMapper.findNextScheduledJobRunId(), jobType, dueAt, JobRunStatus.WAITING, 1, realAt, realAt, "계획 1줄, 건너뜀 0줄"),
        )
    }

    /** 커밋된 시계의 기록과 경계 일의 기록을 지운다. 실제로 커밋하는 테스트의 뒤에 쓴다. */
    fun 시계를_지운다() {
        mapper.deleteJobRuns()
        mapper.deleteClockChanges()
    }
}
