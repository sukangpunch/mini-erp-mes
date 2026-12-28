package com.minierp.core.document.support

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
        if (data.size != texts.size) {
            log.warn("임베딩 서버가 글 {}개에 좌표 {}개를 주었다", texts.size, data.size)
            throw BusinessException(EMBEDDING_UNAVAILABLE)
        }
        return data.map { it.embedding.toFloatArray() }
    }

    companion object {
        private const val PATH = "/v1/embeddings"
        private val log = LoggerFactory.getLogger(OpenAiEmbeddingClient::class.java)
    }
}
