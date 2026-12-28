package com.minierp.core.document.dto.internal

/** 새로 넣거나 바꿔 넣을 문서 하나. 좌표는 트랜잭션 밖에서 미리 받아 둔 것이다(DOC-03의 ②). */
data class DocumentWriteDto(
    /** 이미 있는 문서면 그 번호. 비어 있으면 새로 넣는다 */
    val existingDocumentId: Long?,
    val source: DocumentSourceDto,
    val equipmentId: Long?,
    val moldId: Long?,
    val chunks: List<DocumentChunkDraftDto>,
    /** chunks 와 같은 순서의 좌표 */
    val vectors: List<FloatArray>,
)
