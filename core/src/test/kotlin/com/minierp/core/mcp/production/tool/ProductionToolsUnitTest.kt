package com.minierp.core.mcp.production.tool

import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.exception.MasterErrorCode.EQUIPMENT_NOT_FOUND
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.production.domain.ProcessValue
import com.minierp.core.mes.production.dto.internal.ProcessStatDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendBucketDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendDto
import com.minierp.core.mes.production.dto.internal.ProcessTrendTotalDto
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.quality.domain.DefectBucket
import com.minierp.core.mes.workorder.dto.internal.WorkOrderKeyDto
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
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
import java.time.LocalDateTime

/** 공정값 추이 도구가 입력을 검사하고 MES 의 결과를 에이전트에게 줄 모양으로 바꾸는지를 서비스 없이 확인한다. */
class ProductionToolsUnitTest {

    private val cycleLogService = mockk<CycleLogService>()
    private val equipmentService = mockk<EquipmentService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val productionTools = ProductionTools(cycleLogService, equipmentService, workOrderService)

    @Nested
    @DisplayName("getProcessTrend - 설비나 작업지시의 공정값을 시간 칸마다 본다")
    inner class GetProcessTrend {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비 코드를 번호로 바꾸고 고른 이름을 공정값으로 바꿔 부르며 답의 공정값은 이름으로 담는다`() {
                // given: 7 작업일이 1시간 칸에 꼭 맞는 기간이다
                every { equipmentService.findIdByCode("eq05") } returns 5
                every { cycleLogService.trendOfEquipment(5, DEC_01, DEC_07, DefectBucket.HOUR, listOf(ProcessValue.MOLD_TEMP)) } returns trend()

                // when
                val response = productionTools.getProcessTrend("HOUR", "eq05", null, "2026-12-01", "2026-12-07", listOf("moldTemp"))

                // then
                assertThat(response.equipmentCode).isEqualTo("eq05")
                assertThat(response.fromDate).isEqualTo(DEC_01)
                assertThat(response.toDate).isEqualTo(DEC_07)
                assertThat(response.bucket).isEqualTo(DefectBucket.HOUR)
                assertThat(response.buckets.single().values.keys).containsExactly("moldTemp")
                assertThat(response.buckets.single().values.getValue("moldTemp").avg).isEqualByComparingTo("55")
                assertThat(response.total.cycleCount).isEqualTo(3)
            }

            @Test
            fun `작업지시로 보면 그 작업일을 기간으로 답에 담고 고르지 않으면 빈 목록으로 부른다`() {
                // given
                every { workOrderService.findKeyByNo("WO-9") } returns WorkOrderKeyDto(9, DEC_01)
                every { cycleLogService.trendOfWorkOrder(9, DEC_01, DefectBucket.SHIFT, emptyList()) } returns trend()

                // when
                val response = productionTools.getProcessTrend("SHIFT", null, "WO-9", null, null, null)

                // then
                assertThat(response.workOrderNo).isEqualTo("WO-9")
                assertThat(response.equipmentCode).isNull()
                assertThat(response.fromDate).isEqualTo(DEC_01)
                assertThat(response.toDate).isEqualTo(DEC_01)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `칸의 크기와 공정값의 이름과 기간이 함께 틀리면 모두 한 번에 알리고 서비스를 부르지 않는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { productionTools.getProcessTrend("DAY", "eq05", null, "2026-12-02", "2026-12-01", listOf("temp", "moldTemp")) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage(
                        "${INVALID_REQUEST.code}: ${INVALID_REQUEST.message} (bucket 은 HOUR, SHIFT 가운데 하나여야 합니다: DAY, " +
                            "values 는 cycleTimeSec, barrelTemp, moldTemp, hopperTemp, injectionPressure, injectionSpeed, fillingTimeSec, cushion " +
                            "가운데에서 골라야 합니다: temp, toDate 는 fromDate 보다 앞설 수 없습니다: 2026-12-02 ~ 2026-12-01)",
                    )
                verify(exactly = 0) { cycleLogService.trendOfEquipment(any(), any(), any(), any(), any()) }
            }

            @Test
            fun `교대 칸으로 32 작업일을 보거나 대상이 둘이면 INVALID_REQUEST 다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { productionTools.getProcessTrend("SHIFT", "eq05", null, "2026-12-01", "2027-01-01", null) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("${INVALID_REQUEST.code}: ${INVALID_REQUEST.message} (SHIFT 칸의 기간은 31 작업일을 넘을 수 없습니다: 2026-12-01 ~ 2027-01-01)")
                assertThatThrownBy { productionTools.getProcessTrend("HOUR", "eq05", "WO-9", null, null, null) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage(
                        "${INVALID_REQUEST.code}: ${INVALID_REQUEST.message} " +
                            "(equipmentCode 와 workOrderNo 가운데 하나만 주어야 합니다: equipmentCode=eq05, workOrderNo=WO-9)",
                    )
            }

            @Test
            fun `없는 설비와 없는 작업지시는 그 값과 함께 알린다`() {
                // given
                every { equipmentService.findIdByCode("eq99") } returns null
                every { workOrderService.findKeyByNo("WO-0") } returns null

                // when & then
                assertThatThrownBy { productionTools.getProcessTrend("HOUR", "eq99", null, "2026-12-01", "2026-12-01", null) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("${EQUIPMENT_NOT_FOUND.code}: ${EQUIPMENT_NOT_FOUND.message} (eq99)")
                assertThatThrownBy { productionTools.getProcessTrend("HOUR", null, "WO-0", null, null, null) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("${WORK_ORDER_NOT_FOUND.code}: ${WORK_ORDER_NOT_FOUND.message} (WO-0)")
            }
        }
    }

    private fun trend(): ProcessTrendDto {
        val stat = ProcessStatDto(BigDecimal("55"), BigDecimal("45"), BigDecimal("60"))
        val start = LocalDateTime.of(2026, 12, 1, 10, 0)
        return ProcessTrendDto(
            listOf(ProcessTrendBucketDto(start, start.plusHours(1), null, 3, mapOf(ProcessValue.MOLD_TEMP to stat))),
            ProcessTrendTotalDto(3, mapOf(ProcessValue.MOLD_TEMP to stat)),
        )
    }

    companion object {
        private val DEC_01: LocalDate = LocalDate.of(2026, 12, 1)
        private val DEC_07: LocalDate = LocalDate.of(2026, 12, 7)
    }
}
