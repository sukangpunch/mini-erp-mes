package com.minierp.core.erp.material.service

import com.minierp.core.erp.material.domain.MaterialLot
import com.minierp.core.erp.material.mapper.MaterialLotMapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 자재 LOT 서비스의 로직을 매퍼 없이 확인한다. SQL 은 MaterialLotMapperTest 가 본다. */
class MaterialLotServiceUnitTest {

    private val materialLotMapper = mockk<MaterialLotMapper>()
    private val materialLotService = MaterialLotService(materialLotMapper)

    @Nested
    @DisplayName("findOrCreateUnreceived - LOT 번호의 LOT 를 찾고 없으면 입고 기록 없이 만든다")
    inner class FindOrCreateUnreceived {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `이미 있는 LOT 면 그대로 돌려주고 넣지 않는다`() {
                // given: 다른 자재의 LOT 여도 그대로 돌려준다. 자재가 맞는지는 부르는 쪽이 본다
                val existing = MaterialLot(3, LOT, 99, null, null, null, null)
                every { materialLotMapper.findMaterialLotByLotNo(LOT) } returns existing

                // when
                val lot = materialLotService.findOrCreateUnreceived(LOT, 34)

                // then
                assertThat(lot).isEqualTo(existing)
                verify(exactly = 0) { materialLotMapper.mergeUnreceivedMaterialLot(any()) }
            }

            @Test
            fun `처음 보는 LOT 면 주문과 입고의 네 칸을 비워 넣고 넣은 줄을 돌려준다 (COL-07)`() {
                // given
                val created = MaterialLot(7, LOT, 34, null, null, null, null)
                every { materialLotMapper.findMaterialLotByLotNo(LOT) } returnsMany listOf(null, created)
                every { materialLotMapper.findNextMaterialLotId() } returns 7
                every { materialLotMapper.mergeUnreceivedMaterialLot(created) } returns 1

                // when & then
                assertThat(materialLotService.findOrCreateUnreceived(LOT, 34)).isEqualTo(created)
            }

            @Test
            fun `찾은 뒤 넣기 전에 다른 쪽이 같은 LOT 를 넣었으면 그 줄을 돌려준다`() {
                // given: 넣기는 0 줄이고 다시 읽으면 다른 쪽이 만든 줄이 있다
                val other = MaterialLot(5, LOT, 34, null, null, null, null)
                every { materialLotMapper.findMaterialLotByLotNo(LOT) } returnsMany listOf(null, other)
                every { materialLotMapper.findNextMaterialLotId() } returns 7
                every { materialLotMapper.mergeUnreceivedMaterialLot(any()) } returns 0

                // when & then
                assertThat(materialLotService.findOrCreateUnreceived(LOT, 34)).isEqualTo(other)
            }
        }
    }

    companion object {
        private const val LOT = "LOT-R-ASA-2643A7"
    }
}
