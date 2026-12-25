package com.minierp.core.change.event

/** 변경안이 끝났다(거절됨, 실행됨, 실행 실패). 커밋한 뒤에 시계를 다시 켤지 본다(APV-10). */
data class ChangeRequestEndedEvent(
    val changeRequestId: Long,
)
