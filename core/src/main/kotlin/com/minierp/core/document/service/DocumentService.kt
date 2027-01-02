package com.minierp.core.document.service

import com.minierp.core.document.domain.Document
import com.minierp.core.document.domain.DocumentChunk
import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.dto.internal.DocumentSearchAnswerDto
import com.minierp.core.document.dto.internal.DocumentSyncPlanDto
import com.minierp.core.document.dto.internal.DocumentWriteDto
import com.minierp.core.document.infrastructure.EmbeddingClient
import com.minierp.core.document.mapper.DocumentMapper
import com.minierp.core.document.policy.DocumentSectionFolder
import com.minierp.core.document.policy.FieldWordExpander
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DocumentService(
    private val documentMapper: DocumentMapper,

    private val embeddingClient: EmbeddingClient,
    private val fieldWordExpander: FieldWordExpander,
) {

    /** 넣어 둔 문서 카드 전부. 보낸 원문과 견줘 바뀐 것과 사라진 것을 가른다. */
    @Transactional(readOnly = true)
    fun findAll(): List<Document> = documentMapper.findAll()

    /** 지금 설정의 임베딩 모델. 카드의 모델과 다르면 그 문서를 다시 넣는다(DOC-03). */
    fun embeddingModel(): String = embeddingClient.model

    /** 글마다 좌표. 트랜잭션 밖에서 부른다. 임베딩 서버를 기다리는 동안 DB 연결을 쥐지 않으려는 것이다. */
    fun embed(texts: List<String>): List<FloatArray> = embeddingClient.embed(texts)

    /**
     * 지울 문서와 바꿀 문서의 조각과 카드를 먼저 모두 지우고, 바꿀 문서는 같은 번호로 새 문서와 함께 넣는다(DOC-03의 ③④).
     * 하나씩 고치면 두 문서가 이름표를 맞바꿀 때 먼저 고친 쪽이 유일 제약에 걸린다.
     * 하나라도 실패하면 모두 되돌아가 반만 바뀐 상태가 남지 않는다. 넣은 조각의 수를 돌려준다.
     */
    @Transactional
    fun apply(plan: DocumentSyncPlanDto): Int {
        (plan.deleteDocumentIds + plan.writes.mapNotNull { it.existingDocumentId }).forEach { documentId ->
            documentMapper.deleteChunksByDocumentId(documentId)
            documentMapper.deleteDocument(documentId)
        }

        return plan.writes.sumOf(::write)
    }

    private fun write(write: DocumentWriteDto): Int {
        val document = document(write.existingDocumentId ?: documentMapper.findNextDocumentId(), write)
        documentMapper.insertDocument(document)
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

    /**
     * 질문을 좌표로 바꿔 가까운 조각을 찾는다(DOC-06, DOC-07). 임베딩 서버에 닿지 못하면 EMBEDDING_UNAVAILABLE 이다(DOC-09).
     * 같은 틀의 같은 절은 하나로 접으므로(DOC-12) 후보를 넉넉히 받아 접은 뒤 limit 개를 돌려준다.
     */
    @Transactional(readOnly = true)
    fun search(
        query: String,
        documentType: DocumentType?,
        equipmentId: Long?,
        moldId: Long?,
        defectTypeCode: String?,
        limit: Int,
    ): DocumentSearchAnswerDto {
        // 현장 말의 문서 말을 괄호로 덧붙여 임베딩한다(DOC-15)
        val expandedTerms = fieldWordExpander.expand(query)
        val embeddedQuery = if (expandedTerms.isEmpty()) query else "$query (${expandedTerms.joinToString(" ")})"
        val queryVector = embeddingClient.embed(listOf(embeddedQuery)).single()

        // 접은 뒤 limit 개를 못 채웠는데 받은 만큼 다 왔으면 더 남은 후보가 있으므로 넓혀 다시 받는다(DOC-12)
        var candidateCount = SEARCH_CANDIDATES
        while (true) {
            val candidates = documentMapper.findNearestChunks(
                queryVector,
                embeddingClient.model,
                documentType,
                equipmentId,
                moldId,
                defectTypeCode,
                candidateCount,
            )
            val results = DocumentSectionFolder.fold(candidates, limit)
            if (results.size >= limit || candidates.size < candidateCount) return DocumentSearchAnswerDto(expandedTerms, results)
            candidateCount *= CANDIDATE_GROWTH
        }
    }

    companion object {
        private const val INSERT_BATCH = 100

        /** 접기 전에 받는 후보의 수. 평가(#218)의 흉내에서 50개와 100개의 결과가 같았다 */
        private const val SEARCH_CANDIDATES = 50

        /** 접은 뒤 모자라면 후보를 몇 배로 넓혀 다시 받는가 */
        private const val CANDIDATE_GROWTH = 4
    }
}
