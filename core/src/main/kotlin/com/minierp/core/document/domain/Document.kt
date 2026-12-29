package com.minierp.core.document.domain

import com.minierp.core.global.domain.MirrorsTable
import java.time.LocalDate

/** 문서 검색의 문서 한 장(카드). 조각은 document_chunk 에 따로 있다. */
@MirrorsTable("document")
data class Document(
    val documentId: Long,
    /** 원문의 앞머리에 적힌 코드. 다시 넣을 때 같은 문서를 찾는 열쇠다 */
    val documentCode: String,
    val documentType: DocumentType,
    val title: String,
    /** 답에 다는 출처. 법령은 국가법령정보센터, 생성 문서는 공개 저장소의 그 파일 */
    val sourceUrl: String,
    val effectiveDate: LocalDate,
    val equipmentId: Long?,
    val moldId: Long?,
    val defectTypeCode: String?,
    /** 원문 전체의 SHA-256. 같으면 다시 넣지 않는다(DOC-03) */
    val contentHash: String,
    /** 좌표를 만든 모델. 바뀌면 다시 넣는다(DOC-03) */
    val embeddingModel: String,
)
