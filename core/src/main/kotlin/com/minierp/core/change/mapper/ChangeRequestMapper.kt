package com.minierp.core.change.mapper

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface ChangeRequestMapper {

    /** 변경안 번호를 시퀀스에서 먼저 받는다. */
    fun findNextChangeRequestId(): Long

    /** 기다리는 변경안이 이미 있으면 유일 인덱스가 막는다(APV-09). */
    fun insertChangeRequest(changeRequest: ChangeRequest)

    fun findChangeRequest(changeRequestId: Long): ChangeRequest?

    /** 등록됨이나 승인됨인 변경안. 한 번에 하나뿐이다(APV-09). */
    fun findPendingChangeRequest(): ChangeRequest?

    /** 최근에 올린 것부터. 상태가 null 이면 모든 상태다. */
    fun findChangeRequests(status: ChangeRequestStatus?): List<ChangeRequest>

    /** 등록됨인 줄만 승인됨이나 거절됨으로 고친다. 고친 줄 수를 돌려주고, 이미 정했으면 0 이다. */
    fun updateDecision(
        changeRequestId: Long,
        status: ChangeRequestStatus,
        decidedBy: Long,
        decidedAt: LocalDateTime,
    ): Int
}
