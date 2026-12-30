package com.minierp.core.flow.facade

import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.flow.exception.ResetErrorCode.RESET_DISABLED
import com.minierp.core.flow.exception.ResetErrorCode.RESET_NOT_DRAINED
import com.minierp.core.flow.service.ResetService
import com.minierp.core.flow.support.PendingConfirmation
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.dto.internal.DueJobDto
import com.minierp.core.gameclock.dto.internal.GameClockStatusDto
import com.minierp.core.gameclock.event.FactoryResetEvent
import com.minierp.core.gameclock.exception.GameClockErrorCode.BOUNDARY_RUNNING
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.mes.collector.infrastructure.CollectorBacklog
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.context.ApplicationEventPublisher
import java.time.Duration
import java.time.LocalDateTime

/** 초기화가 시계를 멈추고 기록을 기다린 뒤 비우고 처음 시각으로 되돌리는지 서비스 없이 확인한다. 정말로 비는지는 ResetControllerTest 가 본다. */
class ResetFacadeUnitTest {

    private val scheduledJobFacade = mockk<ScheduledJobFacade>()
    private val resetService = mockk<ResetService>()
    private val gameClock = mockk<GameClock>()
    private val collectorBacklog = mockk<CollectorBacklog>()
    private val pendingConfirmation = PendingConfirmation()
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)

    @BeforeEach
    fun `경비원이 쉬는 사이에 바로 돈다`() {
        val block = slot<() -> GameClockStatusDto>()
        every { scheduledJobFacade.whileAsleep(capture(block)) } answers { block.captured() }
        every { gameClock.isAtBoundary() } returns false
        every { gameClock.canRestart() } returns true
        every { gameClock.beginBoundary() } just runs
        every { gameClock.endBoundary() } just runs
        every { gameClock.pauseIfRunning() } returns true
        every { gameClock.restart() } returns RESTARTED
        every { collectorBacklog.awaitDrained(BOUNDARY_WAIT) } returns true
        every { resetService.deleteTransactionTables() } just runs
    }

    @Nested
    @DisplayName("reset - 거래와 시계를 비우고 처음 시각으로 되돌린다")
    inner class Reset {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `흐르던 시계를 멈추고 남은 기록을 기다린 뒤 비우고 목록을 지운 다음 새 시계를 건다`() {
                // given: RST-06-3. 시계가 흐르고 대기열에 옛 사이클이 남아 있다

                // when
                val status = facade(enabled = true).reset()

                // then: 옛 사이클이 다 들어온 뒤에 비워야 새 공장에 섞이지 않는다
                assertThat(status).isEqualTo(RESTARTED)
                verifyOrder {
                    gameClock.beginBoundary()
                    gameClock.pauseIfRunning()
                    collectorBacklog.awaitDrained(BOUNDARY_WAIT)
                    resetService.deleteTransactionTables()
                    applicationEventPublisher.publishEvent(FactoryResetEvent)
                    gameClock.restart()
                    gameClock.endBoundary()
                }
            }

            @Test
            fun `확인 카드가 떠 있어도 받고 카드를 지운다`() {
                // given: RST-06-2. 05:00 계획 카드가 떠 있다
                val job = DueJobDto(JobType.PLAN, LocalDateTime.of(2026, 12, 2, 5, 0))
                pendingConfirmation.hold(ConfirmationDetailDto(job, null, null))
                every { gameClock.pauseIfRunning() } returns false

                // when
                facade(enabled = true).reset()

                // then
                assertThat(pendingConfirmation.find(job)).isNull()
                verify(exactly = 1) { resetService.deleteTransactionTables() }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `초기화를 끈 환경이면 404 로 거절하고 아무것도 지우지 않는다`() {
                // given: RST-01-2. 정상 시각 버전처럼 끈 설정이다

                // when & then
                assertThatThrownBy { facade(enabled = false).reset() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(RESET_DISABLED)
                verify(exactly = 0) { resetService.deleteTransactionTables() }
                verify(exactly = 0) { gameClock.pauseIfRunning() }
            }

            @Test
            fun `경계의 일이 도는 동안이면 409 로 거절하고 아무것도 지우지 않는다`() {
                // given: RST-06-1. 05:00 에 시계를 멈추고 기록을 기다리는 중이다
                every { gameClock.isAtBoundary() } returns true

                // when & then
                assertThatThrownBy { facade(enabled = true).reset() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(BOUNDARY_RUNNING)
                verify(exactly = 0) { resetService.deleteTransactionTables() }
            }

            @Test
            fun `남은 기록이 시간 안에 다 들어오지 않으면 409 로 거절하고 아무것도 지우지 않는다`() {
                // given: RST-06-3. 비운 뒤에 옛 사이클이 들어오면 새 공장에 섞인다
                every { collectorBacklog.awaitDrained(BOUNDARY_WAIT) } returns false

                // when & then
                assertThatThrownBy { facade(enabled = true).reset() }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(RESET_NOT_DRAINED)
                verify(exactly = 0) { resetService.deleteTransactionTables() }
                verify(exactly = 0) { gameClock.restart() }
                verify(exactly = 1) { gameClock.endBoundary() }
            }
        }
    }

    @Nested
    @DisplayName("생성 - 켠 환경이면 되돌릴 시각이 있는지 띄울 때 본다")
    inner class Create {

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `켰는데 시작 시각이 없거나 따라잡는 시계면 띄우지 않는다`() {
                // given: 다 지운 뒤에야 되돌릴 시각이 없음을 알면 시계의 줄이 사라진 채 남는다
                every { gameClock.canRestart() } returns false

                // when & then
                assertThatThrownBy { facade(enabled = true) }.isInstanceOf(IllegalStateException::class.java)
                assertThat(facade(enabled = false).isEnabled()).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("isEnabled - 이 환경에서 초기화를 쓸 수 있는가")
    inner class IsEnabled {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설정을 그대로 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(facade(enabled = true).isEnabled()).isTrue()
                assertThat(facade(enabled = false).isEnabled()).isFalse()
            }
        }
    }

    private fun facade(enabled: Boolean) = ResetFacade(
        scheduledJobFacade,
        resetService,
        gameClock,
        collectorBacklog,
        pendingConfirmation,
        applicationEventPublisher,
        enabled,
        BOUNDARY_WAIT,
        Duration.ZERO,
    )

    companion object {
        private val BOUNDARY_WAIT: Duration = Duration.ofSeconds(10)
        private val RESTARTED = GameClockStatusDto(LocalDateTime.of(2026, 12, 1, 4, 0), paused = true, speed = 60)
    }
}
