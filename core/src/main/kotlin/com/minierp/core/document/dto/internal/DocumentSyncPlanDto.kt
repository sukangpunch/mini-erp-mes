package com.minierp.core.document.dto.internal

/** 한 트랜잭션에서 할 일(DOC-03의 ③④). 그대로 둘 문서는 담지 않는다. */
data class DocumentSyncPlanDto(
    val writes: List<DocumentWriteDto>,
    val deleteDocumentIds: List<Long>,
)
