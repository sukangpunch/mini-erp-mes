package com.minierp.core.erp.planning.facade

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.service.BomService
import com.minierp.core.master.service.MoldService
import com.minierp.core.erp.planning.dto.internal.ChosenMoldEquipmentDto
import com.minierp.core.erp.planning.dto.internal.MoldEquipmentCandidateDto
import com.minierp.core.erp.planning.dto.internal.NewProductionOrderDto
import com.minierp.core.erp.planning.dto.internal.WorkOrderSlotDto
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_EQUIPMENT_FOR_MOLD
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_SINGLE_SEMI_IN_BOM
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_USABLE_MOLD
import com.minierp.core.erp.planning.policy.LatenessCalculator
import com.minierp.core.erp.planning.policy.MoldEquipmentSelector
import com.minierp.core.erp.planning.policy.OrderQtyCalculator
import com.minierp.core.erp.planning.policy.WorkDaySplitter
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.service.WorkOrderService
import org.springframework.beans.factory.annotation.Value
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 계획한다. 줄 하나가 한 트랜잭션이다.
 * PlanningFacade 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Facade
class LinePlanningFacade(
    private val salesOrderService: SalesOrderService,
    private val stockService: StockService,
    private val bomService: BomService,
    private val moldService: MoldService,
    private val workOrderService: WorkOrderService,
    private val productionOrderService: ProductionOrderService,

    @Value("\${minierp.planning.setup-minutes}") private val setupMinutes: Long,
) {

    /**
     * 예약, 생산오더, 작업지시, 상태 변경이 함께 커밋되거나 함께 되돌아간다. 계획할 수 없으면 업무 예외를 던진다.
     *
     * @param workingDays 계획한 작업일 뒤의 근무일들
     * @return 납품할 것이 준비되는 날
     */
    // 입구가 열쇠를 쥔 트랜잭션 안에서 부른다. 거기에 합쳐지면 줄마다 따로 커밋할 수 없으므로 새 트랜잭션을 연다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun plan(
        line: OpenSalesOrderLineDto,
        now: LocalDateTime,
        workingDays: WorkingDays,
    ): LocalDate {
        val today = now.toLocalDate()

        // 계획은 재고를 먼저 본다. 완제품 재고에서 채우고 남은 것만 조립한다
        val assemblyRequiredQty = line.orderQty - stockService.reserveUpTo(line.salesOrderLineId, line.itemId, line.orderQty, now)
        if (assemblyRequiredQty == 0L) {
            salesOrderService.markPlanned(line.salesOrderLineId)
            return today
        }

        val semi = bomService.findSemiComponents(line.itemId).singleOrNull()
            ?: throw BusinessException(NO_SINGLE_SEMI_IN_BOM, listOf("${line.orderNo}의 ${line.lineNo}번 줄"))
        // 계획한 작업일의 다음 근무일 06시부터 넣는다. 새벽은 전날 작업일이라 달력의 날짜로 세면 하루를 비운다
        val planStart = WorkDay.startOf(workingDays.nextAfter(WorkDay.dateOf(now)) ?: throw BusinessException(NO_SLOT_IN_WORK_CALENDAR))

        // 조립이 버릴 것까지 성형품이 필요하므로 조립의 지시 수량을 사출보다 먼저 정한다
        val assembly = choose(line.itemId, planStart)
        val assemblyPlannedQty = OrderQtyCalculator.calculate(assemblyRequiredQty, assembly.option.expectedYield, assembly.option.cavityCount)
        val assemblyOrderId = productionOrderService.create(
            NewProductionOrderDto(line.salesOrderLineId, null, line.itemId, assemblyRequiredQty, assemblyPlannedQty, line.dueDate),
            today,
        )

        // 성형품도 재고에서 먼저 채우고 남은 것만 찍는다
        val semiNeededQty = semi.qtyPer.multiply(BigDecimal.valueOf(assemblyPlannedQty)).setScale(0, RoundingMode.CEILING).longValueExact()
        val moldingRequiredQty = semiNeededQty - stockService.reserveUpTo(line.salesOrderLineId, semi.itemId, semiNeededQty, now)
        val assemblyStartAt = if (moldingRequiredQty == 0L) {
            assembly.startAt
        } else {
            val lastMoldingWorkDate = planMolding(line, semi.itemId, moldingRequiredQty, assemblyOrderId, today, planStart, workingDays)
            // 조립 작업지시는 그 성형품을 만드는 사출 작업지시의 다음 근무일 이후로 잡는다
            val afterMolding = WorkDay.startOf(workingDays.nextAfter(lastMoldingWorkDate) ?: throw BusinessException(NO_SLOT_IN_WORK_CALENDAR))
            maxOf(assembly.startAt, afterMolding)
        }
        val assemblySlots = createWorkOrders(assemblyOrderId, assembly, assemblyStartAt, assemblyPlannedQty, workingDays)

        salesOrderService.markPlanned(line.salesOrderLineId)
        return LatenessCalculator.readyDateAfter(assemblySlots.last().workDate)
    }

    // 금형과 설비를 함께 고른다. 금형이 없는 것과 올릴 설비가 없는 것은 이유를 나눠 알린다
    private fun choose(
        itemId: Long,
        planStart: LocalDateTime,
    ): ChosenMoldEquipmentDto {
        val options = moldService.findOptions(itemId)
        if (options.isEmpty()) {
            throw BusinessException(if (moldService.countAvailable(itemId) == 0L) NO_USABLE_MOLD else NO_EQUIPMENT_FOR_MOLD)
        }

        val candidateToOption = options.associateBy { candidateOf(it, planStart) }
        val selected = checkNotNull(MoldEquipmentSelector.select(candidateToOption.keys.toList()))
        return ChosenMoldEquipmentDto(candidateToOption.getValue(selected), selected.startAt, selected.needsSetup)
    }

    private fun candidateOf(
        option: MoldEquipmentOptionDto,
        planStart: LocalDateTime,
    ): MoldEquipmentCandidateDto {
        val lastOnEquipment = workOrderService.findLastOnEquipment(option.equipmentId)
        val moldFreeAt = workOrderService.findMoldFreeAt(option.moldId)
        // 금형의 마지막 작업이 이 설비의 마지막 작업이면 금형이 이미 올라가 있어 셋업이 없다
        val isMoldMounted = lastOnEquipment != null && lastOnEquipment.moldId == option.moldId && lastOnEquipment.plannedEndAt == moldFreeAt

        return MoldEquipmentCandidateDto(
            moldCode = option.moldCode,
            equipmentCode = option.equipmentCode,
            startAt = MoldEquipmentSelector.earliestStart(planStart, lastOnEquipment?.plannedEndAt, moldFreeAt),
            needsSetup = !isMoldMounted,
            expectedYield = option.expectedYield,
            cycleTimeSec = option.stdCycleTimeSec,
        )
    }

    // 사출의 생산오더와 작업지시를 만들고 마지막 사출의 작업일을 돌려준다
    private fun planMolding(
        line: OpenSalesOrderLineDto,
        semiItemId: Long,
        requiredQty: Long,
        assemblyOrderId: Long,
        today: LocalDate,
        planStart: LocalDateTime,
        workingDays: WorkingDays,
    ): LocalDate {
        val molding = choose(semiItemId, planStart)
        // 지시 수량 = 필요 수량 ÷ 금형의 예상 수율
        val plannedQty = OrderQtyCalculator.calculate(requiredQty, molding.option.expectedYield, molding.option.cavityCount)
        val moldingOrderId = productionOrderService.create(
            NewProductionOrderDto(line.salesOrderLineId, assemblyOrderId, semiItemId, requiredQty, plannedQty, line.dueDate),
            today,
        )
        return createWorkOrders(moldingOrderId, molding, molding.startAt, plannedQty, workingDays).last().workDate
    }

    // 지시 수량을 작업일마다의 작업지시로 나눠 만든다
    private fun createWorkOrders(
        productionOrderId: Long,
        chosen: ChosenMoldEquipmentDto,
        startAt: LocalDateTime,
        plannedQty: Long,
        workingDays: WorkingDays,
    ): List<WorkOrderSlotDto> {
        val option = chosen.option
        val slots = WorkDaySplitter.split(startAt, plannedQty, option.cavityCount, option.stdCycleTimeSec, chosen.needsSetup, setupMinutes, workingDays)

        workOrderService.create(
            slots.map { NewWorkOrderDto(productionOrderId, option.equipmentId, option.moldId, it.workDate, it.startAt, it.endAt, it.qty) },
        )
        return slots
    }
}
