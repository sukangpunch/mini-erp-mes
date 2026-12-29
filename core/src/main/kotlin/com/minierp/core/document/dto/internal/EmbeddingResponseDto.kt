package com.minierp.core.document.dto.internal

/** OpenAI 호환 /v1/embeddings 의 답. 쓰는 칸만 받는다. */
data class EmbeddingResponseDto(
    val data: List<EmbeddingDataDto>,
)
