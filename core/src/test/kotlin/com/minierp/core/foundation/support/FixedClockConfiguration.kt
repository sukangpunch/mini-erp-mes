package com.minierp.core.foundation.support

import com.minierp.core.global.config.ClockConfig
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import java.time.Clock
import java.time.LocalDateTime

/**
 * 멈춘 시계. 테스트의 "지금"은 2026-11-23 월요일 오전 9시다.
 * 날짜에 따라 달라지는 규칙을 요일과 상관없이 같은 결과로 확인할 수 있다.
 */
@TestConfiguration(proxyBeanMethods = false)
class FixedClockConfiguration {

    @Bean
    @Primary
    fun fixedClock(): Clock = Clock.fixed(NOW.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE)

    companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
