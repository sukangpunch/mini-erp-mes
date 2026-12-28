package com.minierp.core.document.service

import com.minierp.core.document.domain.Document
import com.minierp.core.document.domain.DocumentChunk
import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import com.minierp.core.document.dto.internal.DocumentSyncPlanDto
import com.minierp.core.document.dto.internal.DocumentWriteDto
import com.minierp.core.document.mapper.DocumentMapper
import com.minierp.core.document.support.EmbeddingClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DocumentService(
    private val documentMapper: DocumentMapper,

    private val embeddingClient: EmbeddingClient,
) {

    /** 넣어 둔 문서 카드 전부. 보낸 원문과 견줘 바뀐 것과 사라진 것을 가른다. */
    @Transactional(readOnly = true)
    fun findAll(): List<Document> = documentMapper.findAll()

    /** 지금 설정의 임베딩 모델. 카드의 모델과 다르면 그 문서를 다시 넣는다(DOC-03). */
    fun embeddingModel(): String = embeddingClient.model

    /** 글마다 좌표. 트랜잭션 밖에서 부른다. 임베딩 서버를 기다리는 동안 DB 연결을 쥐지 않으려는 것이다. */
    fun embed(texts: List<String>): List<FloatArray> = embeddingClient.embed(texts)

    /**
     * 지울 문서를 지우고, 바꿀 문서는 옛 조각을 지운 뒤 카드를 고치고 새 조각을 넣는다(DOC-03의 ③④).
     * 하나라도 실패하면 모두 되돌아가 반만 바뀐 상태가 남지 않는다. 넣은 조각의 수를 돌려준다.
     */
    @Transactional
    fun apply(plan: DocumentSyncPlanDto): Int {
        plan.deleteDocumentIds.forEach { documentId ->
            documentMapper.deleteChunksByDocumentId(documentId)
            documentMapper.deleteDocument(documentId)
        }

        return plan.writes.sumOf(::write)
    }

    private fun write(write: DocumentWriteDto): Int {
        val existing = write.existingDocumentId
        val document = document(existing ?: documentMapper.findNextDocumentId(), write)
        if (existing == null) {
            documentMapper.insertDocument(document)
        } else {
            documentMapper.deleteChunksByDocumentId(existing)
            documentMapper.updateDocument(document)
        }
        if (write.chunks.isEmpty()) return 0

        val chunkIds = documentMapper.findNextDocumentChunkIds(write.chunks.size)
        val chunks = write.chunks.mapIndexed { index, draft ->
            DocumentChunk(chunkIds[index], document.documentId, draft.chunkNo, draft.sectionLabel, draft.content, write.vectors[index])
        }
        // 한 문장이 너무 커지지 않게 나눠 넣는다. 큰 법령은 조각이 600개를 넘는다
        chunks.chunked(INSERT_BATCH).forEach(documentMapper::insertChunks)
        return chunks.size
    }

    private fun document(
        documentId: Long,
        write: DocumentWriteDto,
    ) = Document(
        documentId = documentId,
        documentCode = write.source.documentCode,
        documentType = write.source.documentType,
        title = write.source.title,
        sourceUrl = write.source.sourceUrl,
        effectiveDate = write.source.effectiveDate,
        equipmentId = write.equipmentId,
        moldId = write.moldId,
        defectTypeCode = write.source.defectTypeCode,
        contentHash = write.source.contentHash,
        embeddingModel = embeddingClient.model,
    )

    /** 질문을 좌표로 바꿔 가까운 조각을 찾는다(DOC-06, DOC-07). 임베딩 서버에 닿지 못하면 EMBEDDING_UNAVAILABLE 이다(DOC-09). */
    @Transactional(readOnly = true)
    fun search(
        query: String,
        documentType: DocumentType?,
        equipmentId: Long?,
        moldId: Long?,
        defectTypeCode: String?,
        limit: Int,
    ): List<DocumentSearchHitDto> {
        val queryVector = embeddingClient.embed(listOf(query)).single()

        return documentMapper.findNearestChunks(queryVector, documentType, equipmentId, moldId, defectTypeCode, limit)
    }

    companion object {
        private const val INSERT_BATCH = 100
    }
}
