package com.minierp.core.mcp.support

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mes.quality.domain.DefectBucket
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

    @Nested
    @DisplayName("parseBucket - 칸의 크기를 읽는다")
    inner class ParseBucket {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `HOUR 와 SHIFT 를 읽는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(listOf("HOUR", "SHIFT").map(::parseBucket)).containsExactly(DefectBucket.HOUR, DefectBucket.SHIFT)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `모르는 크기면 INVALID_REQUEST 에 고를 수 있는 것과 받은 값을 담는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { parseBucket("DAY") }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(it.details).containsExactly("bucket 은 HOUR, SHIFT 가운데 하나여야 합니다: DAY")
                    }
            }
        }
    }

    @Nested
    @DisplayName("collectErrors - 읽다가 난 업무 오류의 글을 모으고 빈 값을 돌려준다")
    inner class CollectErrors {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `읽으면 그 값을 돌려주고 틀리면 글을 모은 뒤 빈 값을 돌려준다`() {
                // given
                val errors = mutableListOf<String>()

                // when
                val read = collectErrors(errors) { parseDate("fromDate", "2026-12-01") }
                val failed = collectErrors(errors) { parseDate("toDate", "12월 2일") }

                // then
                assertThat(read).isEqualTo(LocalDate.of(2026, 12, 1))
                assertThat(failed).isNull()
                assertThat(errors).containsExactly("toDate 는 2026-12-04 모양이어야 합니다: 12월 2일")
            }
        }
    }

    @Nested
    @DisplayName("targetErrors - 설비와 작업지시 가운데 하나와 그에 맞는 기간을 받았는지 본다")
    inner class TargetErrors {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비와 기간 또는 작업지시만 주면 틀린 것이 없다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(targetErrors("eq05", null, "2026-12-01", "2026-12-01")).isEmpty()
                assertThat(targetErrors(null, "WO-1", null, null)).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `대상이 둘이거나 없으면 받은 값과 함께 알린다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(targetErrors("eq05", "WO-1", null, null))
                    .containsExactly("equipmentCode 와 workOrderNo 가운데 하나만 주어야 합니다: equipmentCode=eq05, workOrderNo=WO-1")
                assertThat(targetErrors(null, null, null, null))
                    .containsExactly("equipmentCode 와 workOrderNo 가운데 하나만 주어야 합니다: equipmentCode=없음, workOrderNo=없음")
            }

            @Test
            fun `설비에 기간이 빠지거나 작업지시에 기간을 주면 받은 기간과 함께 알린다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(targetErrors("eq05", null, "2026-12-01", null))
                    .containsExactly("설비로 볼 때는 fromDate 와 toDate 가 필요합니다: fromDate=2026-12-01, toDate=없음")
                assertThat(targetErrors(null, "WO-1", null, "2026-12-01"))
                    .containsExactly("작업지시로 볼 때는 fromDate 와 toDate 를 주지 않습니다: fromDate=없음, toDate=2026-12-01")
            }
        }
    }

    @Nested
    @DisplayName("rangeErrors - 작업일의 범위가 거꾸로이거나 상한을 넘는지 본다")
    inner class RangeErrors {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `상한에 꼭 맞는 기간은 틀린 것이 없다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(rangeErrors(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), 7, "HOUR 칸의 ")).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `상한을 넘으면 어느 칸의 상한인지와 기간을 알린다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(rangeErrors(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), 7, "HOUR 칸의 "))
                    .containsExactly("HOUR 칸의 기간은 7 작업일을 넘을 수 없습니다: 2026-12-01 ~ 2026-12-08")
            }

            @Test
            fun `거꾸로 된 기간은 상한을 몰라도 알린다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThat(rangeErrors(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), null, ""))
                    .containsExactly("toDate 는 fromDate 보다 앞설 수 없습니다: 2026-12-02 ~ 2026-12-01")
            }
        }
    }
}
