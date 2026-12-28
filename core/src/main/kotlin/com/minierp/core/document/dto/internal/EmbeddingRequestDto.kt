package com.minierp.core.document.dto.internal

/** OpenAI 호환 /v1/embeddings 에 보내는 본문. */
data class EmbeddingRequestDto(
    val model: String,
    val input: List<String>,
)
