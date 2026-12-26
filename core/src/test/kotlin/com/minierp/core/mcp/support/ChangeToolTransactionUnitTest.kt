package com.minierp.core.mcp.support

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 트랜잭션이 정말로 열리고 함께 커밋되거나 되돌아가는지는 실제 /mcp 로 부르는 ChangeToolsTest 가 본다. */
class ChangeToolTransactionUnitTest {

    private val changeToolTransaction = ChangeToolTransaction()

    @Nested
    @DisplayName("run - 변경 도구와 그 호출 기록을 한 트랜잭션에서 돌린다")
    inner class Run {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `몸통의 값을 그대로 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(changeToolTransaction.run { 42 }).isEqualTo(42)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `몸통의 예외를 그대로 낸다`() {
                // given
                val error = IllegalStateException("기록 실패")

                // when & then
                assertThatThrownBy { changeToolTransaction.run { throw error } }.isSameAs(error)
            }
        }
    }
}
