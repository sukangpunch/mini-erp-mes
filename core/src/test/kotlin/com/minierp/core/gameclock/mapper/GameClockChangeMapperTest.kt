package com.minierp.core.gameclock.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/** 게임 시계 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class GameClockChangeMapperTest {

    @Autowired
    lateinit var gameClockChangeMapper: GameClockChangeMapper

    @Nested
    @DisplayName("findNextGameClockChangeId - 시계를 바꾼 기록의 번호를 시퀀스에서 받는다")
    inner class FindNextGameClockChangeId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 사이에 다른 문장 없이 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = gameClockChangeMapper.findNextGameClockChangeId()
                val second = gameClockChangeMapper.findNextGameClockChangeId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("insertGameClockChange - 시계를 바꾼 기록을 넣는다")
    inner class InsertGameClockChange {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 줄을 읽으면 같은 내용이고 시각은 1000분의 1초까지 남는다`() {
                // given
                val change = change(ClockChangeType.CATCH_UP, speed = 1_000)

                // when
                gameClockChangeMapper.insertGameClockChange(change)

                // then
                assertThat(gameClockChangeMapper.findLatest()).isEqualTo(change)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `배속이 0 이면 넣지 못한다`() {
                // given: 멈춘 줄에도 다시 갈 때의 배속을 적으므로 0 이 없다
                val change = change(ClockChangeType.PAUSE, speed = 0)

                // when & then: ck_game_clock_change_speed
                assertThatThrownBy { gameClockChangeMapper.insertGameClockChange(change) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("CK_GAME_CLOCK_CHANGE_SPEED")
            }
        }
    }

    @Nested
    @DisplayName("findLatest - 지금의 시계인 마지막 줄을 읽는다")
    inner class FindLatest {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `줄이 여럿이면 가장 나중에 넣은 줄이다`() {
                // given
                val start = change(ClockChangeType.START, speed = 1)
                val speed = change(ClockChangeType.SPEED, speed = 60)
                gameClockChangeMapper.insertGameClockChange(start)
                gameClockChangeMapper.insertGameClockChange(speed)

                // when & then
                assertThat(gameClockChangeMapper.findLatest()).isEqualTo(speed)
            }

            @Test
            fun `줄이 없으면 null 이다`() {
                // given: 시계를 아직 시작하지 않았다. 다른 테스트는 넣은 줄을 지운다

                // when & then
                assertThat(gameClockChangeMapper.findLatest()).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findFirst - 시계가 시작한 첫 줄을 읽는다")
    inner class FindFirst {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `줄이 여럿이면 가장 먼저 넣은 줄이다`() {
                // given
                val start = change(ClockChangeType.START, speed = 1)
                gameClockChangeMapper.insertGameClockChange(start)
                gameClockChangeMapper.insertGameClockChange(change(ClockChangeType.PAUSE, speed = 1))

                // when & then
                assertThat(gameClockChangeMapper.findFirst()).isEqualTo(start)
            }

            @Test
            fun `줄이 없으면 null 이다`() {
                // given: 시계를 아직 시작하지 않았다

                // when & then
                assertThat(gameClockChangeMapper.findFirst()).isNull()
            }
        }
    }

    private fun change(
        changeType: ClockChangeType,
        speed: Long,
    ) = GameClockChange(
        gameClockChangeId = gameClockChangeMapper.findNextGameClockChangeId(),
        changeType = changeType,
        baseReal = LocalDateTime.of(2026, 12, 3, 10, 0, 0, 123_000_000),
        baseGame = LocalDateTime.of(2026, 5, 3, 10, 0, 0, 456_000_000),
        speed = speed,
    )
}
