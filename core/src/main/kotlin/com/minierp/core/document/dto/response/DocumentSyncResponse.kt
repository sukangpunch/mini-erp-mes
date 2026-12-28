package com.minierp.core.document.dto.response

import com.minierp.core.document.dto.internal.DocumentSyncResultDto

/** 넣기의 결과. 새로 넣은, 바꾼, 그대로 둔, 지운 문서의 수와 새로 넣은 조각의 수(DOC-02). */
data class DocumentSyncResponse(
    val created: Int,
    val replaced: Int,
    val unchanged: Int,
    val deleted: Int,
    val chunkCount: Int,
) {
    companion object {
        fun from(result: DocumentSyncResultDto) = DocumentSyncResponse(
            created = result.created,
            replaced = result.replaced,
            unchanged = result.unchanged,
            deleted = result.deleted,
            chunkCount = result.chunkCount,
        )
    }
}
