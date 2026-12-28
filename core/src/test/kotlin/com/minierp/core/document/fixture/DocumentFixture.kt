package com.minierp.core.document.fixture

import com.minierp.core.document.domain.Document
import com.minierp.core.document.domain.DocumentChunk
import com.minierp.core.document.domain.DocumentType
import org.springframework.stereotype.Component
import java.time.LocalDate

/** 문서 검색의 준비 데이터. 좌표는 축 하나만 1 인 1024차원으로 만들어 코사인 거리를 손으로 셀 수 있게 한다. */
@Component
class DocumentFixture(
    private val mapper: DocumentFixtureMapper,
) {

    fun 문서(
        documentId: Long,
        documentCode: String,
        documentType: DocumentType = DocumentType.LAW,
        equipmentId: Long? = null,
        moldId: Long? = null,
        defectTypeCode: String? = null,
        contentHash: String = "a".repeat(64),
    ) = Document(
        documentId = documentId,
        documentCode = documentCode,
        documentType = documentType,
        title = "$documentCode 의 제목",
        sourceUrl = "https://example.com/$documentCode",
        effectiveDate = LocalDate.of(2026, 12, 1),
        equipmentId = equipmentId,
        moldId = moldId,
        defectTypeCode = defectTypeCode,
        contentHash = contentHash,
        embeddingModel = MODEL,
    )

    fun 조각(
        chunkId: Long,
        documentId: Long,
        chunkNo: Long,
        embedding: FloatArray,
        content: String = "본문 $chunkNo",
    ) = DocumentChunk(chunkId, documentId, chunkNo, "제${chunkNo}조", content, embedding)

    fun 조각_수(documentId: Long): Long = mapper.countChunks(documentId)

    fun 조각_번호(documentCode: String): List<Long> = mapper.findChunkIds(documentCode)

    fun 절_이름(documentCode: String): List<String> = mapper.findSectionLabels(documentCode)

    fun 문서_코드(): List<String> = mapper.findDocumentCodes()

    fun 설비_코드(documentCode: String): String? = mapper.findEquipmentCode(documentCode)

    fun 모델을_바꾼다(
        documentCode: String,
        embeddingModel: String,
    ) = mapper.updateEmbeddingModel(documentCode, embeddingModel)

    /** 커밋하는 테스트의 뒤에 쓴다. 조각부터 지운다 */
    fun 문서를_지운다() {
        mapper.deleteChunks()
        mapper.deleteDocuments()
    }

    companion object {
        const val MODEL = "bge-m3"
        const val DIMENSIONS = 1024

        /** axis 축만 1 인 좌표. 서로 다른 축끼리는 코사인 거리가 1 이다 */
        fun 축(axis: Int): FloatArray = FloatArray(DIMENSIONS).also { it[axis] = 1f }

        /** 두 축 사이. weight 가 클수록 a 축에 가깝다 */
        fun 사이(
            a: Int,
            b: Int,
            weight: Float,
        ): FloatArray = FloatArray(DIMENSIONS).also {
            it[a] = weight
            it[b] = 1f - weight
        }
    }
}
