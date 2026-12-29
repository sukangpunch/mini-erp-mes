package com.minierp.core.document.dto.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty

/** 원문 전부. 보내지 않은 문서는 지워지므로 늘 전부를 보낸다(DOC-02, DOC-03). */
data class DocumentSyncRequest(
    @field:NotEmpty
    @field:Valid
    val documents: List<DocumentSourceRequest>?,
)
