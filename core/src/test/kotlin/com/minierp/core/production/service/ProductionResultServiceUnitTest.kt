package com.minierp.core.production.service

import com.minierp.core.production.domain.ProductionResult
import com.minierp.core.production.domain.ResultStatus
import com.minierp.core.production.dto.internal.ShiftResultDto
import com.minierp.core.production.mapper.ProductionResultMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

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
}
