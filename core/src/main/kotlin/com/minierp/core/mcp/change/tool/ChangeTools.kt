package com.minierp.core.mcp.change.tool

import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_FAILED
import com.minierp.core.change.facade.ChangeExecutionFacade
import com.minierp.core.mcp.change.dto.response.ChangeExecutionToolResponse
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mcp.support.toolCall
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

/** 에이전트가 올리고 사람이 승인한 변경안을 다루는 도구. */
@Component
class ChangeTools(
    private val changeExecutionFacade: ChangeExecutionFacade,
) {

    @McpTool(
        name = "execute_change",
        description = "사람이 승인한 변경안을 실행해 작업지시를 옮긴다. 승인된 변경안만 실행한다. " +
            "등록됨, 거절됨, 실행 실패면 CHANGE_REQUEST_NOT_APPROVED, 이미 실행했으면 CHANGE_REQUEST_ALREADY_EXECUTED 오류다. " +
            "실행하기 전에 미리보기를 다시 계산해 승인 때와 설비, 작업일, 기다리게 되는 조립이 다르거나 시작과 끝이 10분 넘게 다르면 " +
            "옮기지 않고 실행 실패로 끝내며, " +
            "CHANGE_REQUEST_FAILED 오류에 변경안 번호와 까닭을 담아 돌려준다. 그때는 새 변경안을 올려 다시 승인받는다. " +
            "실행이 끝나면 성공이든 실패든 멈춰 있던 공장의 시계가 다시 간다.",
        annotations = McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, idempotentHint = false, openWorldHint = false),
    )
    fun executeChange(
        @McpToolParam(description = "실행할 변경안 번호. propose_work_order_change 가 돌려준 changeRequestId", required = true) changeRequestId: Long,
    ): ChangeExecutionToolResponse = toolCall {
        val execution = changeExecutionFacade.execute(changeRequestId)
        when (execution.changeRequest.status) {
            ChangeRequestStatus.EXECUTED -> ChangeExecutionToolResponse.from(execution)
            // 실행 실패는 커밋하고 오류로 알린다(APV-11)
            ChangeRequestStatus.FAILED -> throw ToolCallException(
                CHANGE_REQUEST_FAILED,
                listOf("$changeRequestId", execution.changeRequest.failureReason.orEmpty()),
                keptChangeRequestId = changeRequestId,
            )
            ChangeRequestStatus.PROPOSED,
            ChangeRequestStatus.APPROVED,
            ChangeRequestStatus.REJECTED,
            -> error("실행한 변경안이 끝나지 않았다: $changeRequestId ${execution.changeRequest.status}")
        }
    }
}
