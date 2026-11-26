package com.minierp.core.support

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.oracle.OracleContainer
import org.testcontainers.utility.DockerImageName

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    // infra/docker-compose.yml 과 같은 버전을 쓴다. 올릴 때 함께 올린다.
    @Bean
    @ServiceConnection
    fun oracleFreeContainer(): OracleContainer =
        OracleContainer(DockerImageName.parse("gvenzl/oracle-free:23.26.4"))
}
