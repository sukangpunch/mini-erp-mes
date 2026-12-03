package com.minierp.core.gameclock.service

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.mapper.GameClockChangeMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 게임 시계 서비스의 로직을 매퍼 없이 확인한다. SQL 이 맞는지는 GameClockChangeMapperTest 가 본다. */
class GameClockChangeServiceUnitTest {

    private val gameClockChangeMapper = mockk<GameClockChangeMapper>()
    private val gameClockChangeService = GameClockChangeService(gameClockChangeMapper)

    @Nested
    @DisplayName("record - 시계를 바꾼 기록을 넣는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시퀀스에서 받은 번호로 넣고 넣은 줄을 돌려준다`() {
                // given
                every { gameClockChangeMapper.findNextGameClockChangeId() } returns 5
                every { gameClockChangeMapper.insertGameClockChange(any()) } just runs

                // when
                val change = gameClockChangeService.record(ClockChangeType.SPEED, REAL, GAME, speed = 60)

                // then
                val expected = GameClockChange(5, ClockChangeType.SPEED, REAL, GAME, 60)
                assertThat(change).isEqualTo(expected)
                verify(exactly = 1) { gameClockChangeMapper.insertGameClockChange(expected) }
            }
        }
    }

    @Nested
    @DisplayName("findLatest - 지금의 시계를 읽는다")
    inner class FindLatest {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 마지막 줄을 그대로 돌려준다`() {
                // given
                val latest = GameClockChange(5, ClockChangeType.SPEED, REAL, GAME, 60)
                every { gameClockChangeMapper.findLatest() } returns latest

                // when & then
                assertThat(gameClockChangeService.findLatest()).isEqualTo(latest)
            }
        }
    }

    @Nested
    @DisplayName("findStartedAt - 시계가 시작한 게임 시각을 읽는다")
    inner class FindStartedAt {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `첫 줄의 기준 게임 시각이다`() {
                // given
                every { gameClockChangeMapper.findFirst() } returns GameClockChange(1, ClockChangeType.CATCH_UP, REAL, GAME, 1_000)

                // when & then
                assertThat(gameClockChangeService.findStartedAt()).isEqualTo(GAME)
            }

            @Test
            fun `시작하지 않았으면 null 이다`() {
                // given
                every { gameClockChangeMapper.findFirst() } returns null

                // when & then
                assertThat(gameClockChangeService.findStartedAt()).isNull()
            }
        }
    }

    companion object {
        private val REAL: LocalDateTime = LocalDateTime.of(2026, 12, 3, 10, 0)
        private val GAME: LocalDateTime = LocalDateTime.of(2026, 5, 3, 10, 0)
    }
}
