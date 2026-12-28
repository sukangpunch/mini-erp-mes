package com.minierp.core.document.dto.internal

/** 원문의 `## ` 절 하나. label 은 `## ` 뒤의 글, body 는 다음 절까지의 본문이다. */
data class DocumentSectionDto(
    val label: String,
    val body: String,
)
