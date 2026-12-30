package com.minierp.core.foundation.support

import com.minierp.core.document.exception.DocumentErrorCode.EMBEDDING_UNAVAILABLE
import com.minierp.core.document.infrastructure.EmbeddingClient
import com.minierp.core.global.exception.BusinessException
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * 진짜 임베딩 서버(mlxcel) 대신 쓰는 가짜. 글의 낱말마다 정해진 축에 1을 더해 같은 낱말이 많을수록 가깝다.
 * 테스트가 서버를 끄거나(available) 몇 번 불렸는지(calls) 볼 수 있다. 정답률은 진짜 모델로 평가에서 잰다.
 */
@TestConfiguration(proxyBeanMethods = false)
class FakeEmbeddingConfiguration {

    @Bean
    @Primary
    fun fakeEmbeddingClient(): FakeEmbeddingClient = FakeEmbeddingClient()
}

class FakeEmbeddingClient : EmbeddingClient {

    override val model: String = "fake-embedding"

    @Volatile
    var available: Boolean = true

    @Volatile
    var calls: Int = 0
        private set

    override fun embed(texts: List<String>): List<FloatArray> {
        if (!available) throw BusinessException(EMBEDDING_UNAVAILABLE)
        if (texts.isNotEmpty()) calls++
        return texts.map(::vectorOf)
    }

    fun reset() {
        available = true
        calls = 0
    }

    private fun vectorOf(text: String): FloatArray {
        val vector = FloatArray(DIMENSIONS)
        WORD.findAll(text).forEach { vector[abs(it.value.hashCode()) % DIMENSIONS] += 1f }
        // 낱말이 없는 글도 0 이 아닌 좌표를 가져야 코사인 거리를 잴 수 있다
        vector[DIMENSIONS - 1] += 0.01f
        val norm = sqrt(vector.sumOf { (it * it).toDouble() }).toFloat()
        return FloatArray(DIMENSIONS) { vector[it] / norm }
    }

    companion object {
        private const val DIMENSIONS = 1024
        private val WORD = Regex("[\\p{L}\\p{N}]+")
    }
}
