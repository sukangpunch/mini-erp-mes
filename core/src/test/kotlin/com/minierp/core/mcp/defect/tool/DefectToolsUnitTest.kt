package com.minierp.core.mcp.defect.tool

import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.ItemService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryDto
import com.minierp.core.mes.quality.dto.internal.DefectSummaryLineDto
import com.minierp.core.mes.quality.service.DefectRecordService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

/** 불량 요약 도구가 입력을 검사하고 MES 의 결과를 에이전트에게 줄 모양으로 바꾸는지를 서비스 없이 확인한다. */
class DefectToolsUnitTest {

    private val defectRecordService = mockk<DefectRecordService>()
    private val equipmentService = mockk<EquipmentService>()
    private val itemService = mockk<ItemService>()
    private val defectTools = DefectTools(defectRecordService, equipmentService, itemService)

    @Nested
    @DisplayName("getDefectSummary - 작업일의 범위에서 기준별 불량률을 본다")
    inner class GetDefectSummary {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `품목 코드를 번호로 바꿔 거르고 받은 기간과 기준을 답에 함께 담는다`() {
                // given: 31 작업일이 꼭 맞는 기간이다
                every { itemService.findByItemCodes(listOf("S-RH")) } returns mapOf("S-RH" to Item(8, "S-RH", "성형품", ItemType.SEMI, ItemUnit.EA))
                every { defectRecordService.summarize(NOV_01, DEC_01, DefectGroupBy.ITEM, null, 8) } returns summary()

                // when
                val response = defectTools.getDefectSummary("2026-11-01", "2026-12-01", "ITEM", null, "S-RH")

                // then
                assertThat(response.fromDate).isEqualTo(NOV_01)
                assertThat(response.toDate).isEqualTo(DEC_01)
                assertThat(response.groupBy).isEqualTo(DefectGroupBy.ITEM)
                assertThat(response.lines.single().groupKey).isEqualTo("S-RH")
                assertThat(response.total.defectRate).isEqualByComparingTo("0.2000")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `끝 작업일이 시작보다 앞이면 INVALID_REQUEST 이고 요약을 읽지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { defectTools.getDefectSummary("2026-11-25", "2026-11-24", "LINE", null, null) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (toDate 는 fromDate 보다 앞설 수 없습니다: 2026-11-25 ~ 2026-11-24)")
                verify(exactly = 0) { defectRecordService.summarize(any(), any(), any(), any(), any()) }
            }

            @Test
            fun `기준이 소문자여도 모르는 기준으로 본다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { defectTools.getDefectSummary("2026-11-24", "2026-11-24", "line", null, null) }
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (groupBy 는 LINE, EQUIPMENT, ITEM, DEFECT_TYPE 가운데 하나여야 합니다: line)")
            }

            @Test
            fun `없는 품목으로 거르면 ITEM_NOT_FOUND 에 품목 코드를 담는다`() {
                // given
                every { itemService.findByItemCodes(listOf("X-NOPE")) } returns emptyMap()

                // when & then
                assertThatThrownBy { defectTools.getDefectSummary("2026-11-24", "2026-11-24", "LINE", null, "X-NOPE") }
                    .hasMessage("ITEM_NOT_FOUND: 품목을 찾을 수 없습니다 (X-NOPE)")
            }
        }
    }

    private fun summary(): DefectSummaryDto {
        val line = DefectSummaryLineDto(
            "S-RH", "성형품", 200, 40, BigDecimal("0.2000"), BigDecimal("20.0"), BigDecimal("0.1000"), BigDecimal("0.1000"), 0,
        )
        return DefectSummaryDto(listOf(line), line)
    }

    companion object {
        private val NOV_01: LocalDate = LocalDate.of(2026, 11, 1)
        private val DEC_01: LocalDate = LocalDate.of(2026, 12, 1)
    }
}
