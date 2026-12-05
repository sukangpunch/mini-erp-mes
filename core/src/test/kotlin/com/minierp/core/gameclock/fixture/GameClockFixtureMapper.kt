package com.minierp.core.gameclock.fixture

import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select
import java.time.LocalDateTime

/** 테스트가 게임 시계의 기록을 확인하고 지우려고 쓰는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface GameClockFixtureMapper {

    @Select(
        """
        SELECT sjr.job_type, sjr.due_at, sjr.status, sjr.attempt_count
        FROM scheduled_job_run sjr
        ORDER BY sjr.due_at, CASE sjr.job_type WHEN 'PLAN' THEN 1 WHEN 'SHIFT_CLOSE' THEN 2 ELSE 3 END
        """,
    )
    fun findJobRuns(): List<JobRunRow>

    @Select("SELECT gcc.change_type FROM game_clock_change gcc ORDER BY gcc.game_clock_change_id")
    fun findClockChangeTypes(): List<String>

    @Insert(
        """
        INSERT INTO game_clock_change (game_clock_change_id, change_type, base_real, base_game, speed)
        VALUES (seq_game_clock_change.NEXTVAL, #{changeType}, #{baseReal}, #{baseGame}, #{speed})
        """,
    )
    fun insertClockChange(
        changeType: String,
        baseReal: LocalDateTime,
        baseGame: LocalDateTime,
        speed: Long,
    )

    @Delete("DELETE FROM scheduled_job_run")
    fun deleteJobRuns()

    @Delete("DELETE FROM game_clock_change")
    fun deleteClockChanges()
}
