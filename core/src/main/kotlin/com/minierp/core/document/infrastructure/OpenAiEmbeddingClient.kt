package com.minierp.core.document.infrastructure

import com.minierp.core.document.dto.internal.EmbeddingRequestDto
import com.minierp.core.document.dto.internal.EmbeddingResponseDto
import com.minierp.core.document.exception.DocumentErrorCode.EMBEDDING_UNAVAILABLE
import com.minierp.core.global.exception.BusinessException
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.body

/**
 * OpenAI 호환 /v1/embeddings 를 부른다. 지금은 로컬의 mlxcel(bge-m3)이고, 주소와 모델은 설정값이라 서버를 바꿔도 코드는 그대로다.
 * 한 번에 많이 보내면 서버의 메모리가 모자라 묶음으로 나눠 보낸다.
 */
class OpenAiEmbeddingClient(
    restClientBuilder: RestClient.Builder,
    baseUrl: String,
    override val model: String,
    private val batchSize: Int,
    private val dimensions: Int = DIMENSIONS,
) : EmbeddingClient {

    private val restClient = restClientBuilder.baseUrl(baseUrl).build()

    override fun embed(texts: List<String>): List<FloatArray> = texts.chunked(batchSize).flatMap(::embedBatch)

    private fun embedBatch(texts: List<String>): List<FloatArray> {
        val response = try {
            restClient.post()
                .uri(PATH)
                .contentType(APPLICATION_JSON)
                .body(EmbeddingRequestDto(model, texts))
                .retrieve()
                .body<EmbeddingResponseDto>()
        } catch (e: RestClientException) {
            log.warn("임베딩 서버에 닿지 못했다: {}", e.message)
            throw BusinessException(EMBEDDING_UNAVAILABLE)
        }

        val data = response?.data.orEmpty().sortedBy { it.index }
        if (data.map { it.index } != texts.indices.toList()) {
            log.warn("임베딩 서버가 글 {}개에 index {} 를 주었다", texts.size, data.map { it.index })
            throw BusinessException(EMBEDDING_UNAVAILABLE)
        }
        // 다른 모델을 가리키면 길이가 달라 DB 에서 ORA 오류로 깨진다. 그 전에 쓸 수 없는 임베딩 서버로 본다
        data.firstOrNull { it.embedding.size != dimensions }?.let {
            log.warn("임베딩 서버가 길이 {} 의 좌표를 주었다. 스키마는 {} 이다. 모델 설정을 확인한다", it.embedding.size, dimensions)
            throw BusinessException(EMBEDDING_UNAVAILABLE)
        }
        return data.map { it.embedding.toFloatArray() }
    }

    companion object {
        /** 스키마의 VECTOR(1024, FLOAT32) 와 같다 */
        const val DIMENSIONS = 1024
        private const val PATH = "/v1/embeddings"
        private val log = LoggerFactory.getLogger(OpenAiEmbeddingClient::class.java)
    }
}
