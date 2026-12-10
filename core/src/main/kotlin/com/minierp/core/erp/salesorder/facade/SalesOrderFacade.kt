package com.minierp.core.erp.salesorder.facade

import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.global.stereotype.Facade
import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.service.CustomerService
import com.minierp.core.master.service.ItemService
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.RegisteredSalesOrderDto
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderLineRequest
import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderRequest
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.CUSTOMER_NOT_FOUND
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.INVALID_LINES
import com.minierp.core.erp.salesorder.service.SalesOrderService
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 등록의 흐름. 기준정보(고객, 품목)를 확인한 뒤 수주를 저장한다.
 * 기준정보와 수주는 다른 업무라서 서비스가 서로를 부르지 않고 여기서 엮는다.
 */
@Facade
class SalesOrderFacade(
    private val salesOrderService: SalesOrderService,
    private val customerService: CustomerService,
    private val itemService: ItemService,
    private val scheduledJobRunService: ScheduledJobRunService,

    private val clock: Clock,
) {

    /**
     * 먼저 다 확인하고, 그다음에 넣는다. 줄 하나라도 틀리면 아무것도 넣지 않고 거절한다.
     * 주문서는 한 덩어리의 약속이라, 일부만 받으면 고객은 다 접수됐다고 믿고 우리는 일부만 만들게 된다.
     */
    fun register(request: RegisterSalesOrderRequest): RegisteredSalesOrderDto {
        // 카드에서 본 계획이 실행된 것과 같도록 확인을 기다리는 동안에는 받지 않는다(CNF-03-1)
        scheduledJobRunService.checkNotWaiting()

        // 값이 있는지는 요청의 검증이 이미 확인했다. 여기까지 왔는데 없으면 검증 애노테이션이 빠진 것이다
        val customerId = checkNotNull(request.customerId)
        val emptyLines = checkNotNull(request.lines).mapIndexedNotNull { index, line -> index.takeIf { line == null } }
        if (emptyLines.isNotEmpty()) {
            throw BusinessException(INVALID_REQUEST, emptyLines.map { "lines[$it]: 빈 줄이 있습니다" })
        }
        val lines = request.lines.filterNotNull()

        if (!customerService.exists(customerId)) {
            throw BusinessException(CUSTOMER_NOT_FOUND, listOf("customerId: $customerId"))
        }

        // 주문한 시각은 보내는 쪽이 알려 주면 그것을 쓰고, 없으면 지금으로 채운다
        val orderedAt = request.orderedAt ?: LocalDateTime.now(clock)
        val itemCodeToItem = itemService.findByItemCodes(lines.mapNotNull { it.itemCode })

        val problems = lines.mapIndexedNotNull { index, line ->
            problemOf(line, itemCodeToItem[line.itemCode], orderedAt.toLocalDate())?.let { "${index + 1}번 줄: $it" }
        }
        if (problems.isNotEmpty()) throw BusinessException(INVALID_LINES, problems)

        return salesOrderService.register(
            NewSalesOrderDto(
                customerId = customerId,
                // 빈 글자는 발주번호가 없는 것으로 본다
                customerPoNo = request.customerPoNo?.trim()?.takeIf { it.isNotEmpty() },
                orderedAt = orderedAt,
                lines = lines.map { line ->
                    val item = itemCodeToItem.getValue(checkNotNull(line.itemCode))
                    NewSalesOrderLineDto(item.itemId, item.itemCode, checkNotNull(line.orderQty), checkNotNull(line.dueDate))
                },
            ),
        )
    }

    /** 이 줄을 받을 수 없는 이유. 받을 수 있으면 null. */
    private fun problemOf(
        line: RegisterSalesOrderLineRequest,
        item: Item?,
        orderedDate: LocalDate,
    ): String? {
        if (item == null) return "없는 품목입니다 (${line.itemCode})"

        // 고객에게 파는 것은 완제품뿐이다. else 를 두지 않아, 품목의 종류가 늘면 여기서 컴파일이 깨진다
        val typeProblem = when (item.itemType) {
            ItemType.FINISHED -> null
            ItemType.SEMI -> "반제품은 주문할 수 없습니다 (${item.itemCode})"
            ItemType.RAW -> "원자재는 주문할 수 없습니다 (${item.itemCode})"
        }
        if (typeProblem != null) return typeProblem

        if (checkNotNull(line.dueDate).isBefore(orderedDate)) return "납기가 주문한 날보다 앞입니다 (${line.dueDate})"

        return null
    }
}
