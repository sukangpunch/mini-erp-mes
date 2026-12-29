package com.minierp.core.document.dto.internal

/** 보낸 글 하나의 좌표. index 는 보낸 순서다. */
data class EmbeddingDataDto(
    val index: Int,
    val embedding: List<Float>,
)
