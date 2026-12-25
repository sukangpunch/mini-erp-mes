package com.minierp.core.change.event

/** 변경안이 등록됐다. 커밋한 뒤에 시계를 다시 붙잡는다(APV-10). */
data class ChangeRequestProposedEvent(
    val changeRequestId: Long,
)
