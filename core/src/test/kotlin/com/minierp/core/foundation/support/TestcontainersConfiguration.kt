package com.minierp.core.foundation.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.oracle.OracleContainer
import org.testcontainers.utility.DockerImageName
import java.time.Duration

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    fun oracleFreeContainer(): OracleContainer = ORACLE

    companion object {
        private const val STARTUP_MINUTES = 5L

        // 테스트 전체가 Oracle 하나를 함께 쓴다.
        // 스프링은 설정이 다른 테스트마다(MockMvc 를 쓰는가, 멈춘 시계를 쓰는가) 컨텍스트를 따로 만들고 끝까지 살려 둔다.
        // 컨텍스트마다 컨테이너를 새로 만들면 Oracle 이 여러 개 동시에 떠서, CI 의 작은 러너에서 나중 것이 시간 안에 뜨지 못했다.
        // 이미 뜬 컨테이너를 다시 시작하라는 요청은 아무 일도 하지 않으므로, 같은 것을 여러 컨텍스트에 넘겨도 된다.
        //
        // infra/docker-compose.yml 과 같은 버전을 쓴다. 올릴 때 함께 올린다.
        private val ORACLE: OracleContainer by lazy {
            OracleContainer(DockerImageName.parse("gvenzl/oracle-free:23.26.4"))
                .withStartupTimeout(Duration.ofMinutes(STARTUP_MINUTES))
        }
    }
}
