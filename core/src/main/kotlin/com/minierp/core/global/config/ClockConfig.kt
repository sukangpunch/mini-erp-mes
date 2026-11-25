package com.minierp.core.global.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.ZoneId

/**
 * "지금"을 알려 주는 시계. 코드는 LocalDateTime.now() 를 직접 부르지 않고 이 시계에 묻는다.
 * 테스트는 이 자리에 멈춘 시계를 끼워 날짜에 따라 달라지는 규칙을 확인한다.
 */
@Configuration
class ClockConfig {

    @Bean
    fun clock(): Clock = Clock.system(ZONE)

    companion object {
        // 공장이 하나이고 교대와 작업일이 현장의 하루를 기준으로 돈다.
        val ZONE: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
