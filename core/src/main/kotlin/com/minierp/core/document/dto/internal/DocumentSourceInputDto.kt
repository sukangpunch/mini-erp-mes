package com.minierp.core.document.dto.internal

/** 보내기 스크립트가 보낸 원문 하나. path 는 틀린 곳을 알릴 때만 쓴다. */
data class DocumentSourceInputDto(
    val path: String,
    val content: String,
)
