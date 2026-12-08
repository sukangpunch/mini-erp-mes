package com.minierp.core.mes.collector.facade

import com.minierp.core.mes.collector.dto.internal.CycleMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleValuesDto
import com.minierp.core.mes.collector.dto.internal.StatusMessageDto
import com.minierp.core.mes.collector.exception.CollectorErrorCode.SEQ_CONFLICT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_EQUIPMENT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_WORK_ORDER
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** 수집기 입구의 갈래를 서비스 없이 확인한다. 실제 Oracle 에서의 동작은 CollectorFacadeTest 가 본다. */
class CollectorFacadeUnitTest {

    private val equipmentService = mockk<EquipmentService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val cycleLogService = mockk<CycleLogService>()
    private val equipmentStatusLogService = mockk<EquipmentStatusLogService>()
    private val collectorFacade = CollectorFacade(equipmentService, workOrderService, cycleLogService, equipmentStatusLogService)

    @Nested
    @DisplayName("recordCycle - 사이클 하나를 적는다")
    inner class RecordCycle {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비와 작업지시를 번호로 바꾸고 밀리초를 초로, 공정값을 소수 둘째 자리로 반올림해 넘긴다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                val saved = slot<CycleLog>()
                every { cycleLogService.record(capture(saved)) } returns RecordOutcome.RECORDED

                // when
                val outcome = collectorFacade.recordCycle(cycle(values = values(fillingTimeSec = "4.415")))

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.RECORDED)
                assertThat(saved.captured.equipmentId).isEqualTo(3)
                assertThat(saved.captured.cycleSeq).isEqualTo(1201)
                assertThat(saved.captured.workOrderId).isEqualTo(17)
                assertThat(saved.captured.occurredAt).isEqualTo(AT)
                assertThat(saved.captured.cycleTimeSec).isEqualByComparingTo("55.21")
                assertThat(saved.captured.fillingTimeSec).isEqualByComparingTo("4.42")
                assertThat(saved.captured.barrelTemp).isEqualByComparingTo("250.4")
            }

            @Test
            fun `시각이 밀리초보다 잘게 오면 칸(TIMESTAMP(3))에 맞춰 밀리초까지 잘라 넘긴다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                val saved = slot<CycleLog>()
                every { cycleLogService.record(capture(saved)) } returns RecordOutcome.RECORDED

                // when
                collectorFacade.recordCycle(cycle(at = AT.withNano(418_700_000)))

                // then
                assertThat(saved.captured.occurredAt).isEqualTo(AT)
            }

            @Test
            fun `조립 설비처럼 공정값이 없으면 공정값을 비워 넘긴다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                val saved = slot<CycleLog>()
                every { cycleLogService.record(capture(saved)) } returns RecordOutcome.RECORDED

                // when
                collectorFacade.recordCycle(cycle(values = null))

                // then
                assertThat(saved.captured.barrelTemp).isNull()
                assertThat(saved.captured.cushion).isNull()
            }

            @Test
            fun `이미 같은 내용이 있으면 DUPLICATE 를 그대로 돌려준다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                every { cycleLogService.record(any()) } returns RecordOutcome.DUPLICATE

                // when & then
                assertThat(collectorFacade.recordCycle(cycle())).isEqualTo(RecordOutcome.DUPLICATE)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 순번에 다른 내용이 있으면 SEQ_CONFLICT 로 거절한다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                every { cycleLogService.record(any()) } returns RecordOutcome.CONFLICT

                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(SEQ_CONFLICT) }
            }

            @Test
            fun `설비가 DB 에 없으면 UNKNOWN_EQUIPMENT 로 거절하고 적지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns null

                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_EQUIPMENT) }
                verify(exactly = 0) { cycleLogService.record(any()) }
            }

            @Test
            fun `작업지시가 DB 에 없거나 그 설비에 잡힌 것이 아니면 UNKNOWN_WORK_ORDER 로 거절하고 적지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns null

                // when & then
                assertThatThrownBy { collectorFacade.recordCycle(cycle()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_WORK_ORDER) }
                verify(exactly = 0) { cycleLogService.record(any()) }
            }
        }
    }

    @Nested
    @DisplayName("recordStatus - 설비 상태 하나를 적는다")
    inner class RecordStatus {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비를 번호로 바꿔 순번, 상태, 시각, 사유를 넘긴다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { equipmentStatusLogService.record(3, 88, EquipmentStatus.DOWN, AT, "히터 단선") } returns RecordOutcome.RECORDED

                // when & then
                assertThat(collectorFacade.recordStatus(status())).isEqualTo(RecordOutcome.RECORDED)
            }

            @Test
            fun `사유가 빈 글자이면 Oracle 이 NULL 로 적으므로 비워 넘기고 시각은 밀리초까지 잘라 넘긴다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { equipmentStatusLogService.record(3, 88, EquipmentStatus.DOWN, AT, null) } returns RecordOutcome.RECORDED

                // when & then
                assertThat(collectorFacade.recordStatus(status(at = AT.withNano(418_700_000), reason = ""))).isEqualTo(RecordOutcome.RECORDED)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 순번에 다른 내용이 있으면 SEQ_CONFLICT 로 거절한다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { equipmentStatusLogService.record(any(), any(), any(), any(), any()) } returns RecordOutcome.CONFLICT

                // when & then
                assertThatThrownBy { collectorFacade.recordStatus(status()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(SEQ_CONFLICT) }
            }

            @Test
            fun `설비가 DB 에 없으면 UNKNOWN_EQUIPMENT 로 거절하고 적지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns null

                // when & then
                assertThatThrownBy { collectorFacade.recordStatus(status()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_EQUIPMENT) }
                verify(exactly = 0) { equipmentStatusLogService.record(any(), any(), any(), any(), any()) }
            }
        }
    }

    companion object {
        private val AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 5, 12, 418_000_000)

        private fun values(fillingTimeSec: String = "4.41") = CycleValuesDto(
            BigDecimal("250.4"), BigDecimal("60.2"), BigDecimal("80.1"), BigDecimal("140.3"),
            BigDecimal("55.0"), BigDecimal(fillingTimeSec), BigDecimal("8.0"),
        )

        private fun cycle(
            values: CycleValuesDto? = values(),
            at: LocalDateTime = AT,
        ) = CycleMessageDto("eq03", 1201, at, "WO-17", 55_214, values)

        private fun status(
            at: LocalDateTime = AT,
            reason: String? = "히터 단선",
        ) = StatusMessageDto("eq03", 88, at, EquipmentStatus.DOWN, reason)
    }
}
