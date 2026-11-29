package com.minierp.core

import com.minierp.core.foundation.support.DualMapper
import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import

@Import(TestcontainersConfiguration::class)
@SpringBootTest
class CoreApplicationTests {

    @Autowired
    lateinit var dualMapper: DualMapper

    @Test
    fun contextLoads() {
    }

    @Test
    fun `MyBatis로 DB에 질의한다`() {
        assertThat(dualMapper.selectOne()).isEqualTo(1)
        assertThat(dualMapper.selectDatabaseVersion()).startsWith("23.26")
    }
}
