package com.minierp.core.mcp.defect.tool

import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.ItemService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.quality.domain.DefectGroupBy
import com.minierp.core.mes.quality.dto.internal.DefectSummaryDto
import com.minierp.core.mes.quality.dto.internal.DefectSummaryLineDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineBucketDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineDto
import com.minierp.core.mes.quality.dto.internal.DefectTimelineTotalDto
import com.minierp.core.mes.quality.dto.internal.DefectTypeQtyDto
import com.minierp.core.mes.quality.service.DefectRecordService
import com.minierp.core.mes.workorder.dto.internal.WorkOrderKeyDto
import com.minierp.core.mes.workorder.service.WorkOrderService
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
    private val workOrderService = mockk<WorkOrderService>()
    private val defectTools = DefectTools(defectRecordService, equipmentService, itemService, workOrderService)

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

    @Nested
    @DisplayName("getDefectTimeline - 설비나 작업지시의 불량을 시간 칸마다 본다")
    inner class GetDefectTimeline {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비 코드를 번호로 바꿔 읽고 교대 칸은 31 작업일까지 받는다`() {
                // given: 31 작업일이 꼭 맞는 기간이다
                every { equipmentService.findIdByCode("eq05") } returns 5
                every { defectRecordService.timelineOfEquipment(5, NOV_01, DEC_01, DefectBucket.SHIFT) } returns timeline()

                // when
                val response = defectTools.getDefectTimeline("SHIFT", "eq05", null, "2026-11-01", "2026-12-01")

                // then
                assertThat(response.equipmentCode).isEqualTo("eq05")
                assertThat(response.workOrderNo).isNull()
                assertThat(response.bucket).isEqualTo(DefectBucket.SHIFT)
                assertThat(response.buckets.single().byType.single().defectTypeCode).isEqualTo("BURR")
                assertThat(response.total.defectQty).isEqualTo(20)
            }

            @Test
            fun `작업지시 번호를 줄 번호와 작업일로 바꿔 읽고 그 작업일을 기간으로 답한다`() {
                // given
                every { workOrderService.findKeyByNo("WO-9") } returns WorkOrderKeyDto(9, NOV_24)
                every { defectRecordService.timelineOfWorkOrder(9, NOV_24, DefectBucket.HOUR) } returns timeline()

                // when
                val response = defectTools.getDefectTimeline("HOUR", null, "WO-9", null, null)

                // then
                assertThat(response.workOrderNo).isEqualTo("WO-9")
                assertThat(response.fromDate).isEqualTo(NOV_24)
                assertThat(response.toDate).isEqualTo(NOV_24)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `설비로 볼 때 기간이 빠지면 INVALID_REQUEST 이고 불량을 읽지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { defectTools.getDefectTimeline("HOUR", "eq05", null, "2026-11-24", null) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (설비로 볼 때는 fromDate 와 toDate 가 필요합니다: fromDate=2026-11-24, toDate=없음)")
                verify(exactly = 0) { defectRecordService.timelineOfEquipment(any(), any(), any(), any()) }
            }

            @Test
            fun `칸의 크기가 틀려도 거꾸로 된 기간을 함께 알린다`() {
                // given: 따로 준비할 것이 없다

                // when & then: 칸의 크기를 고쳐 다시 불러야 기간의 오류를 알게 되지 않게 한다
                assertThatThrownBy { defectTools.getDefectTimeline("DAY", "eq05", null, "2026-11-25", "2026-11-24") }
                    .hasMessage(
                        "INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (bucket 은 HOUR, SHIFT 가운데 하나여야 합니다: DAY, " +
                            "toDate 는 fromDate 보다 앞설 수 없습니다: 2026-11-25 ~ 2026-11-24)",
                    )
            }

            @Test
            fun `교대 칸으로 32 작업일이면 INVALID_REQUEST 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { defectTools.getDefectTimeline("SHIFT", "eq05", null, "2026-11-01", "2026-12-02") }
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (SHIFT 칸의 기간은 31 작업일을 넘을 수 없습니다: 2026-11-01 ~ 2026-12-02)")
            }

            @Test
            fun `없는 작업지시면 WORK_ORDER_NOT_FOUND 에 번호를 담는다`() {
                // given
                every { workOrderService.findKeyByNo("WO-NOPE") } returns null

                // when & then
                assertThatThrownBy { defectTools.getDefectTimeline("HOUR", null, "WO-NOPE", null, null) }
                    .hasMessage("WORK_ORDER_NOT_FOUND: 작업지시를 찾을 수 없습니다 (WO-NOPE)")
            }
        }
    }

    private fun timeline(): DefectTimelineDto {
        val byType = listOf(DefectTypeQtyDto("BURR", 20))
        val bucket = DefectTimelineBucketDto(NOV_24.atTime(6, 0), NOV_24.atTime(18, 0), "DAY", 20, 0, byType)
        return DefectTimelineDto(listOf(bucket), DefectTimelineTotalDto(20, 0, byType, 0))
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
        private val NOV_24: LocalDate = LocalDate.of(2026, 11, 24)
    }
}
