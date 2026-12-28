package com.minierp.core.document.domain

import com.minierp.core.global.domain.MirrorsTable

/** 문서의 조각. 법령은 조 하나, 사내 문서는 절 하나이고 긴 것은 나뉜다(DOC-04). */
@MirrorsTable("document_chunk")
data class DocumentChunk(
    val chunkId: Long,
    val documentId: Long,
    /** 문서 안의 순서. 1부터 */
    val chunkNo: Long,
    /** 출처에 쓰는 절의 이름. 나뉜 것은 "(2/3)"이 붙는다 */
    val sectionLabel: String,
    /** 절의 본문. 임베딩할 때 붙인 제목은 넣지 않는다 */
    val content: String,
    /** 좌표 1024개 */
    val embedding: FloatArray,
)
