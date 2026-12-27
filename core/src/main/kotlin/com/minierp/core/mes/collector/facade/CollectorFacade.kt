package com.minierp.core.mes.collector.facade

import com.minierp.core.erp.material.service.MaterialLotService
import com.minierp.core.mes.collector.dto.internal.ChargeMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleMessageDto
import com.minierp.core.mes.collector.dto.internal.StatusMessageDto
import com.minierp.core.mes.collector.exception.CollectorErrorCode.LOT_MATERIAL_MISMATCH
import com.minierp.core.mes.collector.exception.CollectorErrorCode.NON_POSITIVE_QTY
import com.minierp.core.mes.collector.exception.CollectorErrorCode.SEQ_CONFLICT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_EQUIPMENT
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_MATERIAL
import com.minierp.core.mes.collector.exception.CollectorErrorCode.UNKNOWN_WORK_ORDER
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.ItemService
import com.minierp.core.mes.material.service.MaterialChargeService
import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.facade.ProductionResultFacade
import com.minierp.core.mes.production.service.CycleLogService
import com.minierp.core.mes.production.service.EquipmentStatusLogService
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.slf4j.LoggerFactory
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 수집기의 입구. 설비가 보낸 사건 메시지를 DB 의 번호로 바꿔 적는다. 시나리오는 docs/domain/scenarios/collector.md 다.
 * 적지 않을 메시지(번호가 부딪힘, 없는 설비나 작업지시)는 업무 오류로 던져, 받는 쪽이 따로 빼 두는 대기열로 보내게 한다.
 */
@Facade
class CollectorFacade(
    private val productionResultFacade: ProductionResultFacade,

    private val equipmentService: EquipmentService,
    private val workOrderService: WorkOrderService,
    private val cycleLogService: CycleLogService,
    private val equipmentStatusLogService: EquipmentStatusLogService,
    private val itemService: ItemService,
    private val materialLotService: MaterialLotService,
    private val materialChargeService: MaterialChargeService,

    private val clock: Clock,
) {

    /** 사이클 하나를 적는다. 처음 온 것이면 RECORDED, 같은 것이 다시 왔으면 DUPLICATE 다. */
    fun recordCycle(message: CycleMessageDto): RecordOutcome {
        val equipmentId = findEquipmentId(message.equipment)
        // 다른 설비에 잡힌 작업지시면 그 작업지시의 실적이 부풀므로 없는 것과 같이 거절한다(COL-04)
        val workOrderId = workOrderService.findIdOnEquipment(message.workOrder, equipmentId)
            ?: throw BusinessException(UNKNOWN_WORK_ORDER, listOf("설비 ${message.equipment}, 사이클 ${message.seq}, 작업지시 ${message.workOrder}"))

        val values = message.values
        val cycleLog = CycleLog(
            equipmentId, message.seq, workOrderId, toColumnTime(message.at), toSeconds(message.cycleTimeMs),
            values?.barrelTemp?.let(::toColumnScale), values?.moldTemp?.let(::toColumnScale), values?.hopperTemp?.let(::toColumnScale),
            values?.injectionPressure?.let(::toColumnScale), values?.injectionSpeed?.let(::toColumnScale),
            values?.fillingTimeSec?.let(::toColumnScale), values?.cushion?.let(::toColumnScale),
        )
        val outcome = accept(cycleLogService.record(cycleLog), "설비 ${message.equipment}, 사이클 ${message.seq}")

        // 마감한 작업지시에 늦게 온 사이클은 매분 실적이 세지 않으므로 여기서 다시 계산해 정정한다(CNF-07)
        if (outcome == RecordOutcome.RECORDED && workOrderService.isClosed(workOrderId)) correctLate(workOrderId)
        return outcome
    }

    // 사이클은 이미 커밋됐다. 정정이 막혀도 메시지를 따로 빼면 다시 와도 DUPLICATE 라 정정할 길이 없어지므로 남기기만 한다
    private fun correctLate(workOrderId: Long) {
        try {
            productionResultFacade.recalculate(workOrderId, LocalDateTime.now(clock))
        } catch (e: BusinessException) {
            log.warn("늦게 온 사이클의 정정이 막혔다: 작업지시 {} {} {}", workOrderId, e.errorCode.code, e.details)
        }
    }

    /** 설비 상태 하나를 적는다. 처음 온 것이면 RECORDED, 같은 것이 다시 왔으면 DUPLICATE 다. */
    fun recordStatus(message: StatusMessageDto): RecordOutcome {
        val equipmentId = findEquipmentId(message.equipment)
        // Oracle 은 빈 글자를 NULL 로 적는다. 다시 온 메시지를 DB 의 값과 견줄 때 어긋나지 않게 미리 비운다
        val reason = message.reason?.takeIf { it.isNotEmpty() }
        val outcome = equipmentStatusLogService.record(equipmentId, message.seq, message.status, toColumnTime(message.at), reason)
        return accept(outcome, "설비 ${message.equipment}, 상태 ${message.seq}")
    }

    /**
     * 자재 투입 하나를 적는다. 처음 보는 LOT 는 입고 기록 없이 만든다(COL-07). 재고 이동은 쓰지 않는다(COL-08).
     * 처음 온 것이면 RECORDED, 같은 것이 다시 왔으면 DUPLICATE 다.
     */
    fun recordCharge(message: ChargeMessageDto): RecordOutcome {
        val target = "설비 ${message.equipment}, 투입 ${message.seq}"
        val equipmentId = findEquipmentId(message.equipment)
        // 양의 칸(NUMBER(12,3))에 들어갈 때 잘리는 자리를 미리 반올림해 다시 온 메시지와 어긋나지 않게 한다
        val qty = message.kg.setScale(QTY_SCALE, RoundingMode.HALF_UP)
        // 0 이하는 붓지 않은 LOT 를 부은 것으로 보이게 하므로 LOT 를 만들기 전에 드러낸다(COL-10)
        if (qty.signum() <= 0) throw BusinessException(NON_POSITIVE_QTY, listOf("$target, 양 ${message.kg}"))

        // 기준정보와 시뮬레이터의 자재 코드가 어긋난 것이라 드러낸다(COL-09)
        val material = itemService.findByItemCodes(listOf(message.material))[message.material]?.takeIf { it.itemType == ItemType.RAW }
            ?: throw BusinessException(UNKNOWN_MATERIAL, listOf("$target, 자재 ${message.material}"))

        val lot = materialLotService.findOrCreateUnreceived(message.lot, material.itemId)
        if (lot.itemId != material.itemId) throw BusinessException(LOT_MATERIAL_MISMATCH, listOf("$target, LOT ${message.lot}, 자재 ${message.material}"))

        val outcome = materialChargeService.record(equipmentId, message.seq, lot.lotId, qty, toColumnTime(message.at))
        return accept(outcome, target)
    }

    private fun findEquipmentId(equipmentCode: String): Long =
        equipmentService.findIdByCode(equipmentCode) ?: throw BusinessException(UNKNOWN_EQUIPMENT, listOf("설비 $equipmentCode"))

    // 칸(TIMESTAMP(3))은 밀리초까지라, 더 잘게 온 시각은 미리 잘라 다시 온 메시지와 어긋나지 않게 한다
    private fun toColumnTime(at: LocalDateTime): LocalDateTime = at.truncatedTo(ChronoUnit.MILLIS)

    // 사이클 타임은 밀리초로 오고 칸은 초의 소수 둘째 자리까지다
    private fun toSeconds(millis: Long): BigDecimal = toColumnScale(BigDecimal.valueOf(millis).movePointLeft(MILLIS_DIGITS))

    // 칸(NUMBER(8,2))에 들어갈 때 잘리는 자리를 미리 반올림한다. 다시 온 메시지를 DB 의 값과 견줄 때 어긋나지 않게 한다
    private fun toColumnScale(value: BigDecimal): BigDecimal = value.setScale(COLUMN_SCALE, RoundingMode.HALF_UP)

    private fun accept(
        outcome: RecordOutcome,
        target: String,
    ): RecordOutcome = when (outcome) {
        RecordOutcome.RECORDED, RecordOutcome.DUPLICATE -> outcome
        RecordOutcome.CONFLICT -> throw BusinessException(SEQ_CONFLICT, listOf(target))
    }

    companion object {
        private val log = LoggerFactory.getLogger(CollectorFacade::class.java)
        private const val MILLIS_DIGITS = 3
        private const val COLUMN_SCALE = 2
        private const val QTY_SCALE = 3
    }
}
