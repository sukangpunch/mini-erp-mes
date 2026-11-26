package com.minierp.core.global.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.ZoneId

/** 시계가 한국 시간으로 도는지 확인한다. 교대, 작업일, 일마감이 모두 현장의 하루를 기준으로 돈다. */
class ClockConfigUnitTest {

    private val clockConfig = ClockConfig()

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
                val clock = clockConfig.clock()

                // then
                assertThat(clock.zone).isEqualTo(ZoneId.of("Asia/Seoul"))
            }
        }
    }
}
