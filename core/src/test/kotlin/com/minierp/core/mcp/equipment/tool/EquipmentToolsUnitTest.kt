package com.minierp.core.mcp.equipment.tool

import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.domain.Line
import com.minierp.core.master.domain.LineType
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.LineService
import com.minierp.core.mcp.support.ToolCallException
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 설비 도구가 서비스의 결과를 에이전트에게 줄 모양으로 바꾸는 것과 입력을 거르는 것을 서비스 없이 확인한다. */
class EquipmentToolsUnitTest {

    private val equipmentStatusLogService = mockk<EquipmentStatusLogService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val equipmentService = mockk<EquipmentService>()
    private val lineService = mockk<LineService>()
    private val equipmentTools = EquipmentTools(equipmentStatusLogService, workOrderService, equipmentService, lineService, CLOCK)

    @Nested
    @DisplayName("listEquipment - 라인과 설비, 지금 상태와 진행 중인 작업지시를 본다")
    inner class ListEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `새벽에 부르면 전날 작업일의 진척을 읽어 설비마다 붙인다`() {
                // given: 지금은 11-24 03:00 이라 작업일은 11-23 이다
                every { lineService.findAll() } returns listOf(Line(1, "사출 1라인", LineType.INJECTION))
                every { equipmentService.findAll() } returns listOf(Equipment(3, 1, "eq03", "사출기 3", 350), Equipment(4, 1, "eq04", "사출기 4", 350))
                every { equipmentStatusLogService.findCurrent() } returns listOf(
                    EquipmentStatusLog(10, 3, 2, EquipmentStatus.RUNNING, NOW.minusHours(1), null, null, null),
                )
                every { workOrderService.findCurrentProgress(LocalDate.of(2026, 11, 23)) } returns listOf(
                    CurrentProgressDto(3, "WO-1", WorkOrderStatus.RUNNING, "S-LH", 104, 40, 20),
                    CurrentProgressDto(4, "WO-2", WorkOrderStatus.RELEASED, "S-LH", 104, 0, 0),
                )

                // when
                val response = equipmentTools.listEquipment()

                // then
                assertThat(response.at).isEqualTo(NOW)
                assertThat(response.workDate).isEqualTo(LocalDate.of(2026, 11, 23))
                val equipment = response.lines.single().equipment
                assertThat(equipment.map { it.equipmentCode }).containsExactly("eq03", "eq04")
                assertThat(equipment[0].status).isEqualTo(EquipmentStatus.RUNNING)
                assertThat(equipment[0].currentWorkOrder?.producedQty).isEqualTo(40)
                assertThat(equipment[0].currentWorkOrder?.status).isEqualTo(WorkOrderStatus.RUNNING)
                // 도는 것이 없어 다음에 할 것을 고른 설비는 그 작업지시가 아직 내려간 상태라고 알린다
                assertThat(equipment[1].status).isNull()
                assertThat(equipment[1].currentWorkOrder?.status).isEqualTo(WorkOrderStatus.RELEASED)
            }
        }
    }

    @Nested
    @DisplayName("getEquipmentStatusHistory - 설비 하나의 상태 변화와 정지 사유를 본다")
    inner class GetEquipmentStatusHistory {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비 코드를 번호로 바꿔 구간의 상태를 읽는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { equipmentStatusLogService.findBetween(3, FROM, FROM.plusHours(1)) } returns listOf(
                    EquipmentStatusLog(10, 3, 2, EquipmentStatus.DOWN, FROM, null, null, "히터 단선"),
                )

                // when
                val response = equipmentTools.getEquipmentStatusHistory("eq03", "2026-11-23T08:00", "2026-11-23T09:00")

                // then
                assertThat(response.equipmentCode).isEqualTo("eq03")
                assertThat(response.changes.single().reason).isEqualTo("히터 단선")
            }

            @Test
            fun `구간이 꼭 7일이면 읽는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { equipmentStatusLogService.findBetween(3, FROM, FROM.plusDays(7)) } returns emptyList()

                // when & then
                assertThat(equipmentTools.getEquipmentStatusHistory("eq03", "2026-11-23T08:00", "2026-11-30T08:00").changes).isEmpty()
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
                assertThatThrownBy { equipmentTools.getEquipmentStatusHistory("eq99", "2026-11-23T08:00", "2026-11-23T09:00") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessage("EQUIPMENT_NOT_FOUND: 설비를 찾을 수 없습니다 (eq99)")
            }

            @Test
            fun `구간의 끝이 시작과 같거나 이르면 INVALID_REQUEST 이고 읽지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3

                // when & then
                assertThatThrownBy { equipmentTools.getEquipmentStatusHistory("eq03", "2026-11-23T08:00", "2026-11-23T08:00") }
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (to 는 from 보다 늦어야 합니다)")
                verify(exactly = 0) { equipmentStatusLogService.findBetween(any(), any(), any()) }
            }

            @Test
            fun `구간이 7일을 넘으면 INVALID_REQUEST 이다`() {
                // given: 많은 줄을 한 번에 돌려주지 않는다
                every { equipmentService.findIdByCode("eq03") } returns 3

                // when & then
                assertThatThrownBy { equipmentTools.getEquipmentStatusHistory("eq03", "2026-11-23T08:00", "2026-11-30T08:01") }
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (구간은 7일을 넘을 수 없습니다)")
            }

            @Test
            fun `시각의 모양이 틀리면 INVALID_REQUEST 에 칸과 값을 담는다`() {
                // given: 따로 준비할 것이 없다
                // when & then
                assertThatThrownBy { equipmentTools.getEquipmentStatusHistory("eq03", "어제", "2026-11-23T08:00") }
                    .hasMessage("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (from 는 2026-12-04T06:00 모양이어야 합니다: 어제)")
            }
        }
    }

    companion object {
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 24, 3, 0)
        private val FROM: LocalDateTime = LocalDateTime.of(2026, 11, 23, 8, 0)
        private val CLOCK: Clock = Clock.fixed(NOW.atZone(ZoneId.of("Asia/Seoul")).toInstant(), ZoneId.of("Asia/Seoul"))
    }
}
