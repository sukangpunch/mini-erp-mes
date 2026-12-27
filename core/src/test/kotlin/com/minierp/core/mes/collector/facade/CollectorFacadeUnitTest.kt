package com.minierp.core.mes.collector.facade

import com.minierp.core.erp.material.domain.MaterialLot
import com.minierp.core.erp.material.service.MaterialLotService
import com.minierp.core.mes.collector.dto.internal.ChargeMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleValuesDto
import com.minierp.core.mes.collector.dto.internal.StatusMessageDto
import com.minierp.core.mes.collector.exception.CollectorErrorCode.LOT_MATERIAL_MISMATCH
import com.minierp.core.mes.collector.exception.CollectorErrorCode.SEQ_CONFLICT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_EQUIPMENT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.NON_POSITIVE_QTY
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_MATERIAL
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_WORK_ORDER
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.ItemService
import com.minierp.core.mes.material.service.MaterialChargeService
import com.minierp.core.erp.stock.exception.StockErrorCode.CORRECTION_EXCEEDS_STOCK
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.workorder.service.WorkOrderService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/** 수집기 입구의 갈래를 서비스 없이 확인한다. 실제 Oracle 에서의 동작은 CollectorFacadeTest 가 본다. */
class CollectorFacadeUnitTest {

    private val productionResultFacade = mockk<ProductionResultFacade>()
    private val equipmentService = mockk<EquipmentService>()
    private val workOrderService = mockk<WorkOrderService>()
    private val cycleLogService = mockk<CycleLogService>()
    private val equipmentStatusLogService = mockk<EquipmentStatusLogService>()
    private val itemService = mockk<ItemService>()
    private val materialLotService = mockk<MaterialLotService>()
    private val materialChargeService = mockk<MaterialChargeService>()
    private val clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE)
    private val collectorFacade = CollectorFacade(
        productionResultFacade, equipmentService, workOrderService, cycleLogService, equipmentStatusLogService,
        itemService, materialLotService, materialChargeService, clock,
    )

    @BeforeEach
    fun `작업지시는 끝나지 않은 것으로 둔다`() {
        every { workOrderService.isClosed(any()) } returns false
    }

    @Nested
    @DisplayName("recordCycle - 사이클 하나를 적는다")
    inner class RecordCycle {

        @Nested
        @DisplayName("마감한 작업지시에 늦게 온 사이클 (CNF-07)")
        inner class LateCycle {

            @Test
            fun `끝난 작업지시에 처음 온 사이클이면 그 작업지시를 지금으로 다시 계산해 정정하게 한다`() {
                // given: CNF-07-1. WO-17 은 06:00 에 마감됐고, 05:59:50 에 찍힌 사이클이 그 뒤에 들어온다
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                every { cycleLogService.record(any()) } returns RecordOutcome.RECORDED
                every { workOrderService.isClosed(17) } returns true
                every { productionResultFacade.recalculate(17, NOW) } just runs

                // when
                val outcome = collectorFacade.recordCycle(cycle())

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.RECORDED)
                verify(exactly = 1) { productionResultFacade.recalculate(17, NOW) }
            }

            @Test
            fun `같은 사이클이 다시 오면 이미 센 것이라 다시 계산하지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                every { cycleLogService.record(any()) } returns RecordOutcome.DUPLICATE
                every { workOrderService.isClosed(17) } returns true

                // when
                collectorFacade.recordCycle(cycle())

                // then
                verify(exactly = 0) { productionResultFacade.recalculate(any(), any()) }
            }

            @Test
            fun `끝나지 않은 작업지시면 매분 실적이 세므로 여기서 다시 계산하지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                every { cycleLogService.record(any()) } returns RecordOutcome.RECORDED

                // when
                collectorFacade.recordCycle(cycle())

                // then
                verify(exactly = 0) { productionResultFacade.recalculate(any(), any()) }
            }

            @Test
            fun `정정이 업무 규칙으로 막혀도 사이클은 적은 것으로 돌려준다`() {
                // given: 줄일 재고가 없어 정정이 막혔다. 사이클은 이미 커밋됐으므로 메시지를 따로 빼면 안 된다
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { workOrderService.findIdOnEquipment("WO-17", 3) } returns 17
                every { cycleLogService.record(any()) } returns RecordOutcome.RECORDED
                every { workOrderService.isClosed(17) } returns true
                every { productionResultFacade.recalculate(17, NOW) } throws BusinessException(CORRECTION_EXCEEDS_STOCK)

                // when & then
                assertThat(collectorFacade.recordCycle(cycle())).isEqualTo(RecordOutcome.RECORDED)
            }
        }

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

    @Nested
    @DisplayName("recordCharge - 자재 투입 하나를 적는다")
    inner class RecordCharge {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 보는 LOT 면 입고 기록 없이 만든 LOT 에 투입을 잇고 시각은 밀리초까지, 양은 소수 셋째 자리까지 맞춘다 (COL-07)`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { itemService.findByItemCodes(listOf(RESIN)) } returns mapOf(RESIN to resin())
                every { materialLotService.findOrCreateUnreceived(LOT, 34) } returns MaterialLot(7, LOT, 34, null, null, null, null)
                every { materialChargeService.record(3, 12, 7, BigDecimal("25.001"), LocalDateTime.of(2026, 11, 24, 13, 42, 9, 150_000_000)) } returns
                    RecordOutcome.RECORDED

                // when & then
                assertThat(collectorFacade.recordCharge(charge(at = LocalDateTime.of(2026, 11, 24, 13, 42, 9, 150_400_000), kg = "25.0005")))
                    .isEqualTo(RecordOutcome.RECORDED)
            }

            @Test
            fun `같은 투입이 다시 오면 DUPLICATE 를 그대로 돌려준다 (COL-01)`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { itemService.findByItemCodes(listOf(RESIN)) } returns mapOf(RESIN to resin())
                every { materialLotService.findOrCreateUnreceived(LOT, 34) } returns MaterialLot(7, LOT, 34, null, null, null, null)
                every { materialChargeService.record(3, 12, 7, any(), any()) } returns RecordOutcome.DUPLICATE

                // when & then
                assertThat(collectorFacade.recordCharge(charge())).isEqualTo(RecordOutcome.DUPLICATE)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 순번에 다른 내용이면 SEQ_CONFLICT 로 거절한다 (COL-02)`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { itemService.findByItemCodes(listOf(RESIN)) } returns mapOf(RESIN to resin())
                every { materialLotService.findOrCreateUnreceived(LOT, 34) } returns MaterialLot(7, LOT, 34, null, null, null, null)
                every { materialChargeService.record(3, 12, 7, any(), any()) } returns RecordOutcome.CONFLICT

                // when & then
                assertThatThrownBy { collectorFacade.recordCharge(charge()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(SEQ_CONFLICT) }
            }

            @Test
            fun `설비가 DB 에 없으면 UNKNOWN_EQUIPMENT 로 거절하고 LOT 를 만들지 않는다`() {
                // given
                every { equipmentService.findIdByCode("eq03") } returns null

                // when & then
                assertThatThrownBy { collectorFacade.recordCharge(charge()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_EQUIPMENT) }
                verify(exactly = 0) { materialLotService.findOrCreateUnreceived(any(), any()) }
            }

            @Test
            fun `자재가 DB 에 없거나 원자재가 아니면 UNKNOWN_MATERIAL 로 거절하고 LOT 를 만들지 않는다 (COL-09)`() {
                // given: 처음은 없는 코드, 다음은 성형품이다
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { itemService.findByItemCodes(listOf(RESIN)) } returnsMany listOf(
                    emptyMap(),
                    mapOf(RESIN to resin().copy(itemType = ItemType.SEMI, unit = ItemUnit.EA)),
                )

                // when & then
                repeat(2) {
                    assertThatThrownBy { collectorFacade.recordCharge(charge()) }
                        .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(UNKNOWN_MATERIAL) }
                }
                verify(exactly = 0) { materialLotService.findOrCreateUnreceived(any(), any()) }
            }

            @Test
            fun `반올림한 양이 0 이하이면 NON_POSITIVE_QTY 로 거절하고 LOT 를 만들지 않는다 (COL-10)`() {
                // given: 0.0004 는 소수 셋째 자리에서 0 이 된다
                every { equipmentService.findIdByCode("eq03") } returns 3

                // when & then
                listOf("0.0004", "0", "-25.0").forEach { kg ->
                    assertThatThrownBy { collectorFacade.recordCharge(charge(kg = kg)) }
                        .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(NON_POSITIVE_QTY) }
                }
                verify(exactly = 0) { materialLotService.findOrCreateUnreceived(any(), any()) }
            }

            @Test
            fun `LOT 가 이미 다른 자재의 것이면 LOT_MATERIAL_MISMATCH 로 거절하고 투입을 적지 않는다 (COL-09)`() {
                // given: LOT 는 R-PP(33)의 것이다
                every { equipmentService.findIdByCode("eq03") } returns 3
                every { itemService.findByItemCodes(listOf(RESIN)) } returns mapOf(RESIN to resin())
                every { materialLotService.findOrCreateUnreceived(LOT, 34) } returns MaterialLot(7, LOT, 33, null, null, null, null)

                // when & then
                assertThatThrownBy { collectorFacade.recordCharge(charge()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(LOT_MATERIAL_MISMATCH) }
                verify(exactly = 0) { materialChargeService.record(any(), any(), any(), any(), any()) }
            }
        }
    }

    companion object {
        private const val RESIN = "R-ASA"
        private const val LOT = "LOT-R-ASA-2643A7"

        private fun resin() = Item(34, RESIN, "수지 ASA", ItemType.RAW, ItemUnit.KG)

        private fun charge(
            at: LocalDateTime = AT,
            kg: String = "25.0",
        ) = ChargeMessageDto("eq03", 12, at, RESIN, LOT, BigDecimal(kg))

        private val AT: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 5, 12, 418_000_000)
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 6, 0)
        private val ZONE: ZoneId = ZoneId.of("Asia/Seoul")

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
