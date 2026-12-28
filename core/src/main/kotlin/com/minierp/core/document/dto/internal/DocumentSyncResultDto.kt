package com.minierp.core.document.dto.internal

/** 넣기의 결과(DOC-02). 문서의 수와 새로 넣은 조각의 수. */
data class DocumentSyncResultDto(
    val created: Int,
    val replaced: Int,
    val unchanged: Int,
    val deleted: Int,
    val chunkCount: Int,
)
