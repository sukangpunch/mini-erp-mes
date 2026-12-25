package com.minierp.core.global.config

import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.GameClockChange
import com.minierp.core.gameclock.service.GameClockChangeService
import com.minierp.core.gameclock.support.ClockHold
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.support.StaticListableBeanFactory
import java.time.LocalDateTime
import java.time.ZoneId

/** 시계가 한국 시간으로 도는 게임 시계인지 확인한다. 교대, 작업일, 일마감이 모두 현장의 하루를 기준으로 돈다. */
class ClockConfigUnitTest {

    private val clockConfig = ClockConfig()
    private val gameClockChangeService = mockk<GameClockChangeService>()

    // 붙잡는 손이 없는 스프링 컨텍스트 대신
    private val noHolds = StaticListableBeanFactory().getBeanProvider(ClockHold::class.java)

    @Nested
    @DisplayName("clock - 지금을 알려 주는 시계를 만든다")
    inner class Clock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시계를 만들면 한국 시간으로 돈다`() {
                // given: 따로 준비할 것이 없다

                // when
                val clock = clockConfig.clock(gameClockChangeService, enabled = false, speed = 288, catchUpMonths = 7, catchUpSpeed = 1_000, startPaused = false, startAt = "", holds = noHolds)

                // then
                assertThat(clock.zone).isEqualTo(ZoneId.of("Asia/Seoul"))
            }

            @Test
            fun `시계는 저장한 게임 시계의 시각을 알려 준다`() {
                // given: 멈춘 게임 시계. 실제 시각과 상관없이 07-01 06:00 이다
                val paused = LocalDateTime.of(2026, 7, 1, 6, 0)
                every { gameClockChangeService.findLatest() } returns
                    GameClockChange(1, ClockChangeType.PAUSE, LocalDateTime.of(2026, 12, 3, 10, 0), paused, 1)

                // when
                val clock = clockConfig.clock(gameClockChangeService, enabled = false, speed = 288, catchUpMonths = 7, catchUpSpeed = 1_000, startPaused = false, startAt = "", holds = noHolds)

                // then
                assertThat(LocalDateTime.now(clock)).isEqualTo(paused)
            }

            @Test
            fun `시작 시각을 적었으면 처음 켤 때 그 게임 시각에서 멈춘 채 시작한다`() {
                // given: RST-03-2. 저장한 시계가 없다
                every { gameClockChangeService.findLatest() } returns null
                every { gameClockChangeService.record(ClockChangeType.PAUSE, any(), START_AT, 60) } answers {
                    GameClockChange(1, ClockChangeType.PAUSE, secondArg(), START_AT, 60)
                }

                // when
                val clock = clockConfig.clock(gameClockChangeService, enabled = true, speed = 60, catchUpMonths = 0, catchUpSpeed = 1_000, startPaused = true, startAt = "2026-12-01T04:00", holds = noHolds)

                // then
                assertThat(LocalDateTime.now(clock)).isEqualTo(START_AT)
            }
        }
    }

    companion object {
        private val START_AT: LocalDateTime = LocalDateTime.of(2026, 12, 1, 4, 0)
    }
}
