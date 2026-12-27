package com.minierp.core.mcp.material.tool

import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.material.dto.internal.MaterialChargeLineDto
import com.minierp.core.mes.material.service.MaterialChargeService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** 자재 투입 도구가 서비스의 결과를 에이전트에게 줄 모양으로 바꾸는 것과 입력을 거르는 것을 서비스 없이 확인한다. */
class MaterialToolsUnitTest {

    private val materialChargeService = mockk<MaterialChargeService>()
    private val equipmentService = mockk<EquipmentService>()
    private val materialTools = MaterialTools(materialChargeService, equipmentService)

    @Nested
    @DisplayName("getMaterialCharges - 설비 하나에 부은 LOT 를 구간으로 본다")
    inner class GetMaterialCharges {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비 코드를 번호로 바꿔 읽고 입고 기록이 있는지를 입고 시각으로 표시한다 (MCH-04)`() {
                // given: 첫 줄은 입고된 LOT, 둘째 줄은 입고 기록 없는 LOT 다
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { materialChargeService.findLines(3, FROM, FROM.plusHours(4)) } returns listOf(
                    line("LOT-A", "가나화학", FROM.minusDays(3), beforeRange = true),
                    line("LOT-B", null, null, beforeRange = false),
                )

                // when
                val response = materialTools.getMaterialCharges("eq03", "2026-11-24T14:00", "2026-11-24T18:00")

                // then
                assertThat(response.equipmentCode).isEqualTo("eq03")
                assertThat(response.charges).extracting("lotNo", "beforeRange", "received", "supplierName")
                    .containsExactly(
                        tuple("LOT-A", true, true, "가나화학"),
                        tuple("LOT-B", false, false, null),
                    )
            }

            @Test
            fun `구간이 꼭 7일이면 읽는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { materialChargeService.findLines(3, FROM, FROM.plusDays(7)) } returns emptyList()

                // when & then
                assertThat(materialTools.getMaterialCharges("eq03", "2026-11-24T14:00", "2026-12-01T14:00").charges).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 설비면 EQUIPMENT_NOT_FOUND 에 설비 코드를 담는다`() {
                // given
                every { equipmentService.findIdByCode("eq99") } returns null

                // when & then
                assertThatThrownBy { materialTools.getMaterialCharges("eq99", "2026-11-24T14:00", "2026-11-24T18:00") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }

            @Test
            fun `구간의 끝이 시작과 같거나 이르면 INVALID_REQUEST 이고 읽지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3

                // when & then
                assertThatThrownBy { materialTools.getMaterialCharges("eq03", "2026-11-24T14:00", "2026-11-24T14:00") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (to 는 from 보다 늦어야 합니다)")
                verify(exactly = 0) { materialChargeService.findLines(any(), any(), any()) }
            }

            @Test
            fun `구간이 7일을 넘으면 INVALID_REQUEST 이고 읽지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3

                // when & then
                assertThatThrownBy { materialTools.getMaterialCharges("eq03", "2026-11-24T14:00", "2026-12-01T14:01") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (구간은 7일을 넘을 수 없습니다)")
                verify(exactly = 0) { materialChargeService.findLines(any(), any(), any()) }
            }
        }
    }

    private fun line(
        lotNo: String,
        supplierName: String?,
        receivedAt: LocalDateTime?,
        beforeRange: Boolean,
    ) = MaterialChargeLineDto(FROM, 12, "R-ASA", "수지 ASA", lotNo, BigDecimal("25"), supplierName, receivedAt, beforeRange)

    companion object {
        private val FROM: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 0)
    }
}
