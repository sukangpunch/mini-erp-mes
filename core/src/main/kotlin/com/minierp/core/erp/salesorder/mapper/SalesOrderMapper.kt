package com.minierp.core.erp.salesorder.mapper

import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.domain.SalesOrder
import com.minierp.core.erp.salesorder.domain.SalesOrderLine
import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskLineDto
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.PlannedSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderHeadDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderSummaryDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDate

@Mapper
interface SalesOrderMapper {

    /** 수주의 줄 번호를 시퀀스에서 먼저 받는다. 수주번호를 이 번호로 만들고, 줄도 이 번호를 가리킨다. */
    fun findNextSalesOrderId(): Long

    fun insertSalesOrder(salesOrder: SalesOrder)

    /** 수주 줄의 번호를 시퀀스에서 필요한 만큼 한 번에 받는다. 줄마다 DB 를 오가지 않는다. */
    fun findNextSalesOrderLineIds(count: Int): List<Long>

    /** 줄 여러 개를 문장 하나로 넣는다. */
    fun insertSalesOrderLines(lines: List<SalesOrderLine>)

    fun findHeadByOrderNo(orderNo: String): SalesOrderHeadDto?

    fun findLinesByOrderNo(orderNo: String): List<SalesOrderLineDto>

    /** 같은 고객의 같은 발주번호로 이미 들어온 수주의 수주번호. 다시 온 주문을 알아보는 데 쓴다. */
    fun findOrderNoByCustomerPoNo(
        customerId: Long,
        customerPoNo: String,
    ): String?

    fun findSummaries(
        offset: Long,
        size: Int,
    ): List<SalesOrderSummaryDto>

    fun countSalesOrders(): Long

    /**
     * 계획을 기다리는 줄을 계획하는 순서로 읽는다. 납기가 dueLimit 까지인 OPEN 줄이고, 납기가 이미 지난 줄도 들어간다.
     * 순서는 납기, 주문한 시각, 수주번호, 줄 번호다. 앞선 줄이 재고와 설비의 자리를 먼저 가져간다.
     */
    fun findOpenLinesDueBy(dueLimit: LocalDate): List<OpenSalesOrderLineDto>

    /** 납기가 dueLimit 보다 뒤라서 이번 계획에서 손대지 않는 OPEN 줄의 수. */
    fun countOpenLinesDueAfter(dueLimit: LocalDate): Long

    /** 보낼 줄을 보내는 순서로 읽는다. 납기가 dueLimit 까지인 PLANNED 줄이고, 납기가 지난 줄도 들어간다(SHIP-02-2). */
    fun findPlannedLinesDueBy(dueLimit: LocalDate): List<PlannedSalesOrderLineDto>

    /**
     * 납기가 dueLimit 까지인 OPEN, PLANNED 줄을 예약된 양품과 남은 작업지시와 함께 읽는다(DLR-01, DLR-05, DLR-07).
     * 아래쪽 경계가 없으므로 납기가 이미 지난 줄도 들어간다. 순서는 납기, 수주번호, 줄 번호다(DLR-06).
     */
    fun findDeliveryRiskLines(dueLimit: LocalDate): List<DeliveryRiskLineDto>

    /** 줄 하나를 잠그고 읽는다. 없으면 null 이다. */
    fun findLineByIdForUpdate(salesOrderLineId: Long): SalesOrderLine?

    /**
     * 줄의 상태를 from 에서 to 로 바꾼다. 지금의 상태가 from 일 때만 바뀌고, 고친 줄 수(1 또는 0)를 돌려준다.
     * 읽은 뒤에 다른 곳에서 상태가 바뀌었으면 0 이 돌아온다.
     */
    fun updateLineStatus(
        salesOrderLineId: Long,
        from: OrderLineStatus,
        to: OrderLineStatus,
    ): Int
}
