package com.minierp.core.document.dto.internal

import com.minierp.core.document.domain.DocumentType
import java.math.BigDecimal
import java.time.LocalDate

/** 질문과 가까운 조각 하나와 그 문서의 출처(DOC-07). distance 는 코사인 거리로 0 에 가까울수록 가깝다. */
data class DocumentSearchHitDto(
    val documentCode: String,
    val documentType: DocumentType,
    val title: String,
    val sourceUrl: String,
    val effectiveDate: LocalDate,
    val sectionLabel: String,
    val content: String,
    val distance: BigDecimal,
)
