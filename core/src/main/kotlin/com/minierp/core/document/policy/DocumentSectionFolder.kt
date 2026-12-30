package com.minierp.core.document.policy

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.WORK_STANDARD
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import com.minierp.core.document.dto.internal.DocumentSearchResultDto

/**
 * 같은 틀로 찍어 낸 문서에서 절 이름과 본문이 모두 같은 조각을 하나로 접는다(DOC-12).
 * 접지 않으면 같은 글이 상위 자리를 다 차지한다. 본문이 다르면 접지 않는다. 금형마다 다른 성형 조건을 접으면 다른 금형의 숫자로 답하게 된다.
 * 절 이름은 나눔 표시("(1/2)")까지 그대로 견준다. 한 문서의 앞뒤 조각이 서로 접히면 뒤 조각의 글이 사라진다.
 */
object DocumentSectionFolder {

    /** 접는 문서 종류. 불량 가이드, 사내 절차, 법령은 이름이 같아도 내용이 다르다 */
    private val FOLDED_TYPES: Set<DocumentType> = setOf(EQUIPMENT_MANUAL, WORK_STANDARD)

    /** hits 는 가까운 순서여야 한다. 묶음에서 가장 앞의 것이 대표가 된다 */
    fun fold(
        hits: List<DocumentSearchHitDto>,
        limit: Int,
    ): List<DocumentSearchResultDto> {
        val representatives = LinkedHashMap<Any, DocumentSearchHitDto>()
        val folded = HashMap<Any, MutableList<String>>()
        hits.forEachIndexed { index, hit ->
            val key: Any = if (hit.documentType in FOLDED_TYPES) Triple(hit.documentType, hit.sectionLabel, hit.content) else index
            if (representatives.putIfAbsent(key, hit) != null) folded.getOrPut(key) { mutableListOf() } += hit.documentCode
        }
        return representatives.entries
            .take(limit)
            .map { (key, hit) -> DocumentSearchResultDto(hit, folded[key].orEmpty()) }
    }
}
