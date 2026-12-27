package com.minierp.core.mes.material.service

import com.minierp.core.mes.material.domain.MaterialCharge
import com.minierp.core.mes.material.dto.internal.MaterialChargeLineDto
import com.minierp.core.mes.material.mapper.MaterialChargeMapper
import com.minierp.core.mes.production.domain.RecordOutcome
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** 자재 투입 서비스의 로직을 매퍼 없이 확인한다. SQL 은 MaterialChargeMapperTest 가 본다. */
class MaterialChargeServiceUnitTest {

    private val materialChargeMapper = mockk<MaterialChargeMapper>()
    private val materialChargeService = MaterialChargeService(materialChargeMapper)

    @Nested
    @DisplayName("record - 설비가 보낸 투입 하나를 적는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 온 투입이면 번호를 받아 넣고 RECORDED 다`() {
                // given
                every { materialChargeMapper.findNextMaterialChargeId() } returns 40
                every { materialChargeMapper.mergeMaterialCharge(charge(40)) } returns 1

                // when & then
                assertThat(materialChargeService.record(EQUIPMENT_ID, SEQ, LOT_ID, BigDecimal("25.000"), AT)).isEqualTo(RecordOutcome.RECORDED)
            }

            @Test
            fun `같은 순번에 같은 내용이 있으면 양의 자릿수가 달라도 DUPLICATE 다 (COL-01)`() {
                // given: DB 는 25.000 을 25 로 돌려준다
                every { materialChargeMapper.findNextMaterialChargeId() } returns 41
                every { materialChargeMapper.mergeMaterialCharge(any()) } returns 0
                every { materialChargeMapper.findMaterialChargeByChargeSeq(EQUIPMENT_ID, SEQ) } returns charge(40).copy(qty = BigDecimal("25"))

                // when & then
                assertThat(materialChargeService.record(EQUIPMENT_ID, SEQ, LOT_ID, BigDecimal("25.000"), AT)).isEqualTo(RecordOutcome.DUPLICATE)
            }

            @Test
            fun `같은 순번에 LOT, 양, 시각 가운데 하나라도 다르면 CONFLICT 다 (COL-02)`() {
                // given
                every { materialChargeMapper.findNextMaterialChargeId() } returns 41
                every { materialChargeMapper.mergeMaterialCharge(any()) } returns 0
                every { materialChargeMapper.findMaterialChargeByChargeSeq(EQUIPMENT_ID, SEQ) } returnsMany listOf(
                    charge(40).copy(lotId = 99),
                    charge(40).copy(qty = BigDecimal("20")),
                    charge(40).copy(chargedAt = AT.plusSeconds(1)),
                )

                // when
                val outcomes = (1..3).map { materialChargeService.record(EQUIPMENT_ID, SEQ, LOT_ID, BigDecimal("25.000"), AT) }

                // then
                assertThat(outcomes).containsOnly(RecordOutcome.CONFLICT)
            }
        }
    }

    @Nested
    @DisplayName("findLines - 설비의 구간 안 투입과 자재마다 구간 직전의 투입을 본다")
    inner class FindLines {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간 시작의 24시간 전부터 거슬러 본 줄을 그대로 돌려준다`() {
                // given: MCH-03. 하루 넘게 붓지 않은 자재는 호퍼에 없다고 본다
                val from = AT.minusHours(1)
                val to = AT.plusHours(1)
                val lines = listOf(MaterialChargeLineDto(AT, SEQ, "R-ASA", "수지 ASA", "LOT-A", BigDecimal("25"), null, null, false))
                every { materialChargeMapper.findMaterialChargeLines(EQUIPMENT_ID, from.minusHours(24), from, to) } returns lines

                // when & then
                assertThat(materialChargeService.findLines(EQUIPMENT_ID, from, to)).isEqualTo(lines)
            }
        }
    }

    private fun charge(chargeId: Long) = MaterialCharge(chargeId, EQUIPMENT_ID, SEQ, LOT_ID, BigDecimal("25.000"), AT)

    companion object {
        private const val EQUIPMENT_ID = 3L
        private const val SEQ = 12L
        private const val LOT_ID = 7L
        private val AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 13, 42, 9)
    }
}
