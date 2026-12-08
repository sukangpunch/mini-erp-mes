package com.minierp.core.flow.facade

import com.minierp.core.erp.planning.dto.internal.NewProductionOrderDto
import com.minierp.core.erp.planning.exception.PlanningErrorCode.NO_SINGLE_SEMI_IN_BOM
import com.minierp.core.erp.planning.policy.LatenessCalculator
import com.minierp.core.erp.planning.service.ProductionOrderService
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.erp.stock.service.StockService
import com.minierp.core.flow.dto.internal.LinePlanDto
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.master.domain.WorkingDays
import com.minierp.core.master.service.BomService
import com.minierp.core.mes.scheduling.exception.SchedulingErrorCode.NO_SLOT_IN_WORK_CALENDAR
import com.minierp.core.mes.scheduling.facade.SchedulingFacade
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 줄 하나를 계획한다. 줄 하나가 한 트랜잭션이다.
 * ERP(재고 예약, 생산오더)와 MES(금형과 설비, 지시 수량, 작업지시)를 번갈아 부른다. ERP 와 MES 는 서로를 모른다.
 * PlanningFacade 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Facade
class LinePlanningFacade(
    private val schedulingFacade: SchedulingFacade,

    private val salesOrderService: SalesOrderService,
    private val stockService: StockService,
    private val bomService: BomService,
    private val productionOrderService: ProductionOrderService,
) {

    /**
     * 예약, 생산오더, 작업지시, 상태 변경이 함께 커밋되거나 함께 되돌아간다. 계획할 수 없으면 업무 예외를 던진다.
     *
     * @param workingDays 계획한 작업일 뒤의 근무일들
     * @return 준비되는 날과 완제품 재고에서 예약한 수량
     */
    // 입구가 열쇠를 쥔 트랜잭션 안에서 부른다. 거기에 합쳐지면 줄마다 따로 커밋할 수 없으므로 새 트랜잭션을 연다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun plan(
        line: OpenSalesOrderLineDto,
        now: LocalDateTime,
        workingDays: WorkingDays,
    ): LinePlanDto {
        val today = now.toLocalDate()

        // 계획은 재고를 먼저 본다. 완제품 재고에서 채우고 남은 것만 조립한다
        val reservedQty = stockService.reserveUpTo(line.salesOrderLineId, line.itemId, line.orderQty, now)
        val assemblyRequiredQty = line.orderQty - reservedQty
        if (assemblyRequiredQty == 0L) {
            salesOrderService.markPlanned(line.salesOrderLineId)
            return LinePlanDto(today, reservedQty)
        }

        val semi = bomService.findSemiComponents(line.itemId).singleOrNull()
            ?: throw BusinessException(NO_SINGLE_SEMI_IN_BOM, listOf("${line.orderNo}의 ${line.lineNo}번 줄"))
        // 계획한 작업일의 다음 근무일 06시부터 넣는다. 새벽은 전날 작업일이라 달력의 날짜로 세면 하루를 비운다
        val planStart = WorkDay.startOf(workingDays.nextAfter(WorkDay.dateOf(now)) ?: throw BusinessException(NO_SLOT_IN_WORK_CALENDAR))

        // 조립이 버릴 것까지 성형품이 필요하므로 조립의 지시 수량을 사출보다 먼저 정한다
        val assembly = schedulingFacade.choose(line.itemId, planStart)
        val assemblyPlannedQty = schedulingFacade.plannedQtyOf(assemblyRequiredQty, assembly)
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
        val assemblySlots = schedulingFacade.createWorkOrders(assemblyOrderId, assembly, assemblyStartAt, assemblyPlannedQty, workingDays)

        salesOrderService.markPlanned(line.salesOrderLineId)
        return LinePlanDto(LatenessCalculator.readyDateAfter(assemblySlots.last().workDate), reservedQty)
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
        val molding = schedulingFacade.choose(semiItemId, planStart)
        val plannedQty = schedulingFacade.plannedQtyOf(requiredQty, molding)
        val moldingOrderId = productionOrderService.create(
            NewProductionOrderDto(line.salesOrderLineId, assemblyOrderId, semiItemId, requiredQty, plannedQty, line.dueDate),
            today,
        )
        return schedulingFacade.createWorkOrders(moldingOrderId, molding, molding.startAt, plannedQty, workingDays).last().workDate
    }
}
