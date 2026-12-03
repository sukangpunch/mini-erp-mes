package com.minierp.core.gameclock.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.fixture.GameClockFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDateTime

/**
 * 시계를 바꾼 기록이 부른 쪽의 트랜잭션과 따로 커밋되는지 실제 Oracle 에서 확인한다.
 * 게임 시계는 저장한 줄을 쥐고 시각을 내므로, 업무가 되돌아갈 때 그 줄만 사라지면 쥔 줄과 DB가 어긋난다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class GameClockChangeServiceTransactionalTest {

    @Autowired
    lateinit var gameClockChangeService: GameClockChangeService

    @Autowired
    lateinit var transactionTemplate: TransactionTemplate

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @AfterEach
    fun `넣은 것을 지운다`() {
        gameClockFixture.시계를_지운다()
    }

    @Nested
    @DisplayName("record - 시계를 바꾼 기록을 한 줄 넣는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `부른 쪽의 트랜잭션이 되돌아가도 시계를 바꾼 기록은 남는다`() {
                // given: 계획처럼 트랜잭션 안에서 처음 시계를 물어 시작 줄을 넣고, 그 계획이 업무 규칙으로 물러난다
                val started = LocalDateTime.of(2026, 12, 3, 10, 0)

                // when
                assertThatThrownBy {
                    transactionTemplate.executeWithoutResult {
                        gameClockChangeService.record(ClockChangeType.CATCH_UP, started, started.minusMonths(7), 1_000)
                        throw IllegalStateException("계획이 물러난다")
                    }
                }.isInstanceOf(IllegalStateException::class.java)

                // then
                assertThat(gameClockChangeService.findLatest())
                    .extracting({ it?.changeType }, { it?.baseReal }, { it?.baseGame })
                    .containsExactly(ClockChangeType.CATCH_UP, started, started.minusMonths(7))
            }
        }
    }
}
