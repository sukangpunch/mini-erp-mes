package com.minierp.core.document.config

import com.minierp.core.document.infrastructure.EmbeddingClient
import com.minierp.core.document.infrastructure.OpenAiEmbeddingClient
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

/** 임베딩 서버의 주소와 모델은 설정값이다. 6단계에서 서버가 어디의 임베딩을 쓸지 정해도 코드는 그대로다. */
@Configuration
class EmbeddingClientConfig {

    @Bean
    fun embeddingClient(
        @Value("\${minierp.document.embedding.base-url}") baseUrl: String,
        @Value("\${minierp.document.embedding.model}") model: String,
        @Value("\${minierp.document.embedding.batch-size}") batchSize: Int,
        @Value("\${minierp.document.embedding.connect-timeout}") connectTimeout: Duration,
        @Value("\${minierp.document.embedding.read-timeout}") readTimeout: Duration,
    ): EmbeddingClient {
        val requestFactory = JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(connectTimeout).build())
            .apply { setReadTimeout(readTimeout) }
        return OpenAiEmbeddingClient(RestClient.builder().requestFactory(requestFactory), baseUrl, model, batchSize)
    }
}
