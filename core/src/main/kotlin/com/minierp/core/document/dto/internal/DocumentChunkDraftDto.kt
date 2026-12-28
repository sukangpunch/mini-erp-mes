package com.minierp.core.document.dto.internal

/** 넣기 전의 조각. embedText 는 좌표를 만들 때만 쓰고 DB 에는 content 만 들어간다(DOC-04). */
data class DocumentChunkDraftDto(
    val chunkNo: Long,
    val sectionLabel: String,
    val content: String,
    val embedText: String,
)
