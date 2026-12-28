package com.minierp.core.document.dto.internal

import com.minierp.core.document.domain.DocumentType
import java.time.LocalDate

/** 공통 모양의 원문 하나를 읽은 것(DOC-01). 이름표는 아직 코드이고, 번호로 바꾸는 것은 파사드가 기준정보에서 한다. */
data class DocumentSourceDto(
    val documentCode: String,
    val documentType: DocumentType,
    val title: String,
    val sourceUrl: String,
    val effectiveDate: LocalDate,
    val equipmentCode: String?,
    val moldCode: String?,
    val defectTypeCode: String?,
    val sections: List<DocumentSectionDto>,
    /** 원문 전체의 SHA-256(16진수 64자) */
    val contentHash: String,
)
