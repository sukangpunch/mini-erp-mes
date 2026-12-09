package com.minierp.core.mes.production.service

import com.minierp.core.mes.production.domain.ProductionResult
import com.minierp.core.mes.production.domain.ResultStatus
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.production.mapper.ProductionResultMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 생산실적 서비스의 로직을 매퍼 없이 확인한다. SQL 은 ProductionResultMapperTest 가 본다. */
class ProductionResultServiceUnitTest {

    private val productionResultMapper = mockk<ProductionResultMapper>()
    private val productionResultService = ProductionResultService(productionResultMapper)

    @Nested
    @DisplayName("save - 다시 계산한 실적을 넣거나 고친다")
    inner class Save {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `교대마다 열린 실적으로 넣거나 고친다`() {
                // given
                every { productionResultMapper.mergeProductionResult(any()) } just runs

                // when
                productionResultService.save(7, listOf(ShiftResultDto(1, 880, 1760, 20, 1740), ShiftResultDto(2, 960, 1920, 16, 1904)))

                // then: 새로 넣는 줄은 열린 상태다. 이미 마감된 줄의 상태는 매퍼가 건드리지 않는다
                verifyOrder {
                    productionResultMapper.mergeProductionResult(ProductionResult(7, 1, 880, 1760, 20, 1740, ResultStatus.OPEN, null))
                    productionResultMapper.mergeProductionResult(ProductionResult(7, 2, 960, 1920, 16, 1904, ResultStatus.OPEN, null))
                }
            }

            @Test
            fun `실적이 없으면 DB 에 가지 않는다`() {
                // given: 찍은 것이 없다

                // when
                productionResultService.save(7, emptyList())

                // then
                verify(exactly = 0) { productionResultMapper.mergeProductionResult(any()) }
            }
        }
    }

    @Nested
    @DisplayName("findByWorkOrderId - 작업지시 하나의 실적을 읽는다")
    inner class FindByWorkOrderId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 실적을 그대로 돌려준다`() {
                // given
                val results = listOf(ProductionResult(7, 1, 880, 1760, 20, 1740, ResultStatus.OPEN, null))
                every { productionResultMapper.findByWorkOrderId(7) } returns results

                // when & then
                assertThat(productionResultService.findByWorkOrderId(7)).isEqualTo(results)
            }
        }
    }

    @Nested
    @DisplayName("correct - 마감된 실적을 다시 계산한 값으로 고친다")
    inner class Correct {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다시 계산한 숫자로 마감된 줄을 고친다`() {
                // given
                every { productionResultMapper.correctClosedResult(any()) } returns 1

                // when
                productionResultService.correct(7, ShiftResultDto(1, 52, 104, 5, 99))

                // then
                verify(exactly = 1) { productionResultMapper.correctClosedResult(ProductionResult(7, 1, 52, 104, 5, 99, ResultStatus.CLOSED, null)) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `고친 줄이 없으면 재고를 정정하기 전에 멈춘다`() {
                // given: 마감된 줄이 없다. 이대로 재고를 정정하면 실적과 어긋난다
                every { productionResultMapper.correctClosedResult(any()) } returns 0

                // when & then
                assertThatThrownBy { productionResultService.correct(7, ShiftResultDto(1, 52, 104, 5, 99)) }.isInstanceOf(IllegalStateException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("close - 열린 실적 하나를 마감한다")
    inner class Close {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `마감했으면 참을 돌려준다`() {
                // given
                every { productionResultMapper.closeProductionResult(7, 1, AT_1800) } returns 1

                // when & then
                assertThat(productionResultService.close(7, 1, AT_1800)).isTrue()
            }

            @Test
            fun `이미 마감되어 있었으면 거짓을 돌려준다`() {
                // given: 재고에 두 번 넣지 않게 부르는 쪽이 이 값을 본다
                every { productionResultMapper.closeProductionResult(7, 1, AT_1800) } returns 0

                // when & then
                assertThat(productionResultService.close(7, 1, AT_1800)).isFalse()
            }
        }
    }

    @Nested
    @DisplayName("sumClosedGoodQty - 생산오더의 마감된 양품을 더한다")
    inner class SumClosedGoodQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `마감된 양품의 합을 돌려준다`() {
                // given
                every { productionResultMapper.sumClosedGoodQty(12) } returns 98

                // when & then
                assertThat(productionResultService.sumClosedGoodQty(12)).isEqualTo(98L)
            }

            @Test
            fun `마감된 실적이 없으면 0 이다`() {
                // given
                every { productionResultMapper.sumClosedGoodQty(12) } returns null

                // when & then
                assertThat(productionResultService.sumClosedGoodQty(12)).isEqualTo(0L)
            }
        }
    }

    @Nested
    @DisplayName("sumGoodQty - 생산오더의 양품을 마감과 관계없이 더한다")
    inner class SumGoodQty {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `양품의 합을 돌려주고 실적이 없으면 0 이다`() {
                // given
                every { productionResultMapper.sumGoodQty(12) } returns 2002
                every { productionResultMapper.sumGoodQty(13) } returns null

                // when & then
                assertThat(productionResultService.sumGoodQty(12)).isEqualTo(2002L)
                assertThat(productionResultService.sumGoodQty(13)).isEqualTo(0L)
            }
        }
    }

    companion object {
        private val AT_1800: LocalDateTime = LocalDateTime.of(2026, 11, 24, 18, 0)
    }
}
