package com.minierp.core.mcp.support

import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_FAILED
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.SALES_ORDER_NOT_FOUND
import com.minierp.core.global.exception.BusinessException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/**
 * 도구의 몸통에서 난 오류가 에이전트에게 어떤 글로 가는지 확인한다.
 * Spring AI 는 예외의 메시지와 맨 안쪽 원인의 메시지를 그대로 오류 결과에 담으므로, 원인의 글이 새지 않아야 한다.
 */
class ToolCallUnitTest {

    @Nested
    @DisplayName("toolCall - 도구의 몸통을 돌리고 오류를 도구의 오류로 바꾼다")
    inner class ToolCall {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `몸통이 끝나면 그 값을 그대로 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = toolCall { 42 }

                // then
                assertThat(result).isEqualTo(42)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `업무 오류가 나면 오류 코드와 메시지와 틀린 값을 한 줄로 알린다`() {
                // given
                val error = BusinessException(SALES_ORDER_NOT_FOUND, listOf("SO-NOPE"))

                // when & then
                assertThatThrownBy { toolCall { throw error } }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("SALES_ORDER_NOT_FOUND: 수주를 찾을 수 없습니다 (SO-NOPE)")
            }

            @Test
            fun `업무 오류가 아닌 예외가 나면 그 글을 숨기고 처리하지 못했다고만 알린다`() {
                // given: DB 오류의 글에는 SQL 과 접속 주소가 들어 있을 수 있다
                val error = IllegalStateException("ORA-12541: jdbc:oracle:thin:@//oracle:1521 SELECT * FROM sales_order")

                // when & then: 원인을 붙이면 Spring AI 가 그 글을 덧붙이므로 원인도 붙이지 않는다
                assertThatThrownBy { toolCall { throw error } }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("INTERNAL_ERROR: 요청을 처리하지 못했습니다")
                    .hasNoCause()
            }

            @Test
            fun `몸통이 도구의 오류를 직접 내면 남긴 변경안 번호와 함께 그대로 알린다`() {
                // given: 실행 실패는 커밋하고 오류로 알린다(APV-11)
                val error = ToolCallException(CHANGE_REQUEST_FAILED, listOf("7", "자리가 바뀜"), keptChangeRequestId = 7)

                // when & then
                assertThatThrownBy { toolCall { throw error } }
                    .isSameAs(error)
                    .hasMessage("CHANGE_REQUEST_FAILED: 변경안을 실행하지 못했습니다 (7, 자리가 바뀜)")
            }
        }
    }
}
