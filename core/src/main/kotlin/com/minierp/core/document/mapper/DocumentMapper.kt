package com.minierp.core.document.mapper

import com.minierp.core.document.domain.Document
import com.minierp.core.document.domain.DocumentChunk
import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import org.apache.ibatis.annotations.Mapper

@Mapper
interface DocumentMapper {

    fun findAll(): List<Document>

    fun findNextDocumentId(): Long

    fun findNextDocumentChunkIds(count: Int): List<Long>

    fun insertDocument(document: Document)

    fun updateDocument(document: Document)

    fun deleteChunksByDocumentId(documentId: Long)

    fun deleteDocument(documentId: Long)

    fun insertChunks(chunks: List<DocumentChunk>)

    fun findNearestChunks(
        queryVector: FloatArray,
        documentType: DocumentType?,
        equipmentId: Long?,
        moldId: Long?,
        defectTypeCode: String?,
        limit: Int,
    ): List<DocumentSearchHitDto>
}
