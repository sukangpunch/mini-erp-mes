package com.minierp.core.document.dto.internal

/** 원문 하나를 읽은 결과. 틀린 곳이 있으면 source 는 비고 errors 에 모두 담긴다(DOC-11). */
data class DocumentParseResultDto(
    val source: DocumentSourceDto?,
    val errors: List<String>,
)
