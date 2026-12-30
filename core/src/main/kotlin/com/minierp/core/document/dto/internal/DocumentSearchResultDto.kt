package com.minierp.core.document.dto.internal

/** 접은 뒤의 검색 결과 한 줄(DOC-12). sameSectionIn 은 같은 이름의 절이 있어 이 줄에 접힌 문서의 코드이고, 가까운 순서다. */
data class DocumentSearchResultDto(
    val hit: DocumentSearchHitDto,
    val sameSectionIn: List<String>,
)
