package com.minierp.core.foundation.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.testcontainers.oracle.OracleContainer
import org.testcontainers.utility.DockerImageName
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.time.Duration
import java.util.Base64

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    fun oracleFreeContainer(): OracleContainer = ORACLE

    /** JWT 키 쌍을 저장소에 두지 않으려고 테스트를 시작할 때 만든다. 모든 컨텍스트가 같은 쌍을 쓴다(AUTH-02) */
    @Bean
    fun jwtKeyPairProperties(): DynamicPropertyRegistrar = DynamicPropertyRegistrar { registry ->
        registry.add("minierp.auth.jwt.private-key") { Base64.getEncoder().encodeToString(JWT_KEY_PAIR.private.encoded) }
        registry.add("minierp.auth.jwt.public-key") { Base64.getEncoder().encodeToString(JWT_KEY_PAIR.public.encoded) }
    }

    companion object {
        private const val STARTUP_MINUTES = 5L
        private const val RSA_KEY_BITS = 2048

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

        private val JWT_KEY_PAIR: KeyPair by lazy {
            KeyPairGenerator.getInstance("RSA").apply { initialize(RSA_KEY_BITS) }.generateKeyPair()
        }
    }
}
