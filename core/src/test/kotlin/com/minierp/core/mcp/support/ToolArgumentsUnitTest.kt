package com.minierp.core.mcp.support

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** 에이전트가 글로 보낸 날짜와 시각을 읽는 것을 확인한다. 틀리면 어느 칸의 어떤 값인지 알려야 에이전트가 고쳐 다시 부른다. */
class ToolArgumentsUnitTest {

    @Nested
    @DisplayName("parseDate - 날짜를 읽는다")
    inner class ParseDate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `연-월-일 이면 그 날짜다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(parseDate("workDate", "2026-12-04")).isEqualTo(LocalDate.of(2026, 12, 4))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `모양이 틀리면 INVALID_REQUEST 에 칸의 이름과 값을 담는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { parseDate("workDate", "12/04") }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(it.details).containsExactly("workDate 는 2026-12-04 모양이어야 합니다: 12/04")
                    }
            }
        }
    }

    @Nested
    @DisplayName("parseDateTime - 시각을 읽는다")
    inner class ParseDateTime {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `연-월-일T시-분 이면 그 시각이다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(parseDateTime("from", "2026-12-04T06:00")).isEqualTo(LocalDateTime.of(2026, 12, 4, 6, 0))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `모양이 틀리면 INVALID_REQUEST 에 칸의 이름과 값을 담는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { parseDateTime("from", "2026-12-04") }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(it.details).containsExactly("from 는 2026-12-04T06:00 모양이어야 합니다: 2026-12-04")
                    }
            }
        }
    }
}
