package com.minierp.core.erp.salesorder.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.domain.WorkDay
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.domain.SalesOrder
import com.minierp.core.erp.salesorder.domain.SalesOrderLine
import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskDto
import com.minierp.core.erp.salesorder.dto.internal.NewSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.OpenSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.PlannedSalesOrderLineDto
import com.minierp.core.erp.salesorder.dto.internal.RegisteredSalesOrderDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderDetailDto
import com.minierp.core.erp.salesorder.dto.response.SalesOrderPageResponse
import com.minierp.core.erp.salesorder.dto.response.SalesOrderResponse
import com.minierp.core.erp.salesorder.dto.response.SalesOrderSummaryResponse
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.DUPLICATE_CUSTOMER_PO_NO
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.LINE_NOT_FOUND
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.LINE_NOT_OPEN
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.LINE_NOT_PLANNED
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.SALES_ORDER_NOT_FOUND
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class SalesOrderService(
    private val salesOrderMapper: SalesOrderMapper,

    private val clock: Clock,
) {

    /**
     * 수주를 저장한다. 머리와 줄은 한 트랜잭션이다. 줄을 넣다 실패하면 머리도 남지 않는다.
     *
     * 같은 고객의 같은 발주번호가 이미 있으면 새로 저장하지 않는다. 내용이 같으면 이미 있는 수주를 돌려주고,
     * 다르면 거절한다. 그래서 응답을 받지 못한 쪽이 몇 번을 다시 보내도 수주는 한 건이다.
     */
    @Transactional
    fun register(newSalesOrder: NewSalesOrderDto): RegisteredSalesOrderDto {
        // 요청의 검증이 이미 막지만, 다른 곳(배치)에서 부를 때도 줄 없는 수주가 들어가지 않게 한다
        require(newSalesOrder.lines.isNotEmpty()) { "수주에는 줄이 하나 이상 있어야 한다" }

        val customerPoNo = newSalesOrder.customerPoNo
        if (customerPoNo != null) {
            val existingOrderNo = salesOrderMapper.findOrderNoByCustomerPoNo(newSalesOrder.customerId, customerPoNo)
            if (existingOrderNo != null) return replay(existingOrderNo, newSalesOrder)
        }

        val salesOrderId = salesOrderMapper.findNextSalesOrderId()
        val salesOrder = SalesOrder(
            salesOrderId = salesOrderId,
            orderNo = orderNoOf(newSalesOrder, salesOrderId),
            customerId = newSalesOrder.customerId,
            customerPoNo = customerPoNo,
            orderedAt = newSalesOrder.orderedAt,
        )

        try {
            salesOrderMapper.insertSalesOrder(salesOrder)
        } catch (exception: DuplicateKeyException) {
            // 위에서 "아직 없다"고 확인한 뒤, 넣기 전에 같은 발주번호의 다른 요청이 먼저 들어간 경우다.
            // 확인만으로는 막을 수 없고 유일 인덱스가 마지막으로 막는다. 먼저 들어간 수주를 다시 읽어 같은 기준으로 처리한다.
            val winnerOrderNo = customerPoNo
                ?.takeIf { exception.message.orEmpty().contains(CUSTOMER_PO_NO_INDEX, ignoreCase = true) }
                ?.let { salesOrderMapper.findOrderNoByCustomerPoNo(newSalesOrder.customerId, it) }
                ?: throw exception
            return replay(winnerOrderNo, newSalesOrder)
        }

        // 줄의 번호도 넣기 전에 먼저 받는다. 번호가 있어야 줄을 나타내는 값을 만들 수 있다
        val lineIds = salesOrderMapper.findNextSalesOrderLineIds(newSalesOrder.lines.size)
        salesOrderMapper.insertSalesOrderLines(
            newSalesOrder.lines.mapIndexed { index, line ->
                SalesOrderLine(
                    salesOrderLineId = lineIds[index],
                    salesOrderId = salesOrderId,
                    lineNo = index + 1L,
                    itemId = line.itemId,
                    orderQty = line.orderQty,
                    dueDate = line.dueDate,
                    status = OrderLineStatus.OPEN,
                )
            },
        )

        return RegisteredSalesOrderDto(salesOrder.orderNo, created = true)
    }

    /**
     * 같은 고객의 같은 발주번호로 다시 온 요청을 이미 있는 수주와 견준다.
     * 비교하는 것은 줄마다의 품목, 수량, 납기다. 줄의 순서는 보지 않는다. 같은 주문을 다시 보내면서 줄의 순서만 달라질 수 있다.
     * 수주번호와 주문한 시각은 비교하지 않는다.
     * 주문한 시각은 요청에 없으면 받은 순간으로 채워지므로 다시 보낸 요청마다 달라질 수 있다.
     */
    private fun replay(
        existingOrderNo: String,
        newSalesOrder: NewSalesOrderDto,
    ): RegisteredSalesOrderDto {
        val existingLines = salesOrderMapper.findLinesByOrderNo(existingOrderNo)
            .map { Triple(it.itemCode, it.orderQty, it.dueDate) }
            .sortedWith(LINE_ORDER)
        val requestedLines = newSalesOrder.lines
            .map { Triple(it.itemCode, it.orderQty, it.dueDate) }
            .sortedWith(LINE_ORDER)

        if (existingLines != requestedLines) {
            throw BusinessException(
                DUPLICATE_CUSTOMER_PO_NO,
                listOf("이미 있는 수주: $existingOrderNo"),
            )
        }

        return RegisteredSalesOrderDto(existingOrderNo, created = false)
    }

    // 사람이 읽고 말하기 좋게 날짜와 순번으로 만든다. 순번은 수주의 줄 번호라 겹치지 않는다.
    private fun orderNoOf(
        newSalesOrder: NewSalesOrderDto,
        salesOrderId: Long,
    ) = "$ORDER_NO_PREFIX-${newSalesOrder.orderedAt.format(ORDER_NO_DATE)}-${salesOrderId.toString().padStart(ORDER_NO_SEQ_LENGTH, '0')}"

    @Transactional(readOnly = true)
    fun get(orderNo: String): SalesOrderResponse {
        val detail = getDetail(orderNo)

        return SalesOrderResponse.of(detail.head, detail.lines)
    }

    /** 다른 모듈(mcp)이 쓰는 공개 창구. API 의 응답 모양 대신 내부의 모양으로 돌려준다. */
    @Transactional(readOnly = true)
    fun getDetail(orderNo: String): SalesOrderDetailDto {
        val head = salesOrderMapper.findHeadByOrderNo(orderNo)
            ?: throw BusinessException(SALES_ORDER_NOT_FOUND, listOf(orderNo))

        return SalesOrderDetailDto(head, salesOrderMapper.findLinesByOrderNo(orderNo))
    }

    /**
     * 납기가 가까운 수주 줄 중 예약된 양품이 필요 수량에 모자란 줄만 돌려준다(DLR-01, DLR-03).
     * 기간은 게임 시각의 오늘(작업일)부터 withinDays 일이고, 지난 납기는 항상 들어간다(DLR-02).
     */
    @Transactional(readOnly = true)
    fun getDeliveryRisk(withinDays: Int): DeliveryRiskDto {
        if (withinDays !in 1..MAX_WITHIN_DAYS) {
            throw BusinessException(INVALID_REQUEST, listOf("withinDays 는 1부터 $MAX_WITHIN_DAYS 사이여야 합니다: $withinDays"))
        }

        val baseDate = WorkDay.dateOf(LocalDateTime.now(clock))
        val dueLimit = baseDate.plusDays(withinDays - 1L)
        val lines = salesOrderMapper.findDeliveryRiskLines(dueLimit)
        val riskyLines = lines.filter { it.shortageQty > 0 }

        return DeliveryRiskDto(
            withinDays = withinDays,
            baseDate = baseDate,
            dueLimit = dueLimit,
            totalLineCount = lines.size.toLong(),
            riskyLineCount = riskyLines.size.toLong(),
            lines = riskyLines,
        )
    }

    @Transactional(readOnly = true)
    fun getPage(
        page: Int,
        size: Int,
    ): SalesOrderPageResponse = SalesOrderPageResponse(
        items = salesOrderMapper.findSummaries(page.toLong() * size, size).map(SalesOrderSummaryResponse::from),
        page = page,
        size = size,
        total = salesOrderMapper.countSalesOrders(),
    )

    /** 계획을 기다리는 줄을 계획하는 순서로 읽는다. 순서는 SQL 이 정한다. */
    @Transactional(readOnly = true)
    fun findOpenLinesDueBy(dueLimit: LocalDate): List<OpenSalesOrderLineDto> = salesOrderMapper.findOpenLinesDueBy(dueLimit)

    @Transactional(readOnly = true)
    fun countOpenLinesDueAfter(dueLimit: LocalDate): Long = salesOrderMapper.countOpenLinesDueAfter(dueLimit)

    /** 줄을 계획한 것으로 바꾼다. 예약과 생산오더를 만든 것과 같은 트랜잭션에서 부른다. */
    @Transactional
    fun markPlanned(salesOrderLineId: Long) {
        val updated = salesOrderMapper.updateLineStatus(salesOrderLineId, OrderLineStatus.OPEN, OrderLineStatus.PLANNED)
        if (updated == 0) {
            throw BusinessException(LINE_NOT_OPEN, listOf("수주 줄 $salesOrderLineId"))
        }
    }

    @Transactional(readOnly = true)
    fun findPlannedLinesDueBy(dueLimit: LocalDate): List<PlannedSalesOrderLineDto> = salesOrderMapper.findPlannedLinesDueBy(dueLimit)

    /** 줄 하나를 잠근다. 잠금은 부르는 쪽의 트랜잭션이 끝날 때 풀리므로 트랜잭션 안에서만 부른다. */
    @Transactional(propagation = Propagation.MANDATORY)
    fun lockLine(salesOrderLineId: Long): SalesOrderLine =
        salesOrderMapper.findLineByIdForUpdate(salesOrderLineId) ?: throw BusinessException(LINE_NOT_FOUND, listOf("수주 줄 $salesOrderLineId"))

    /** 줄을 납품 완료로 바꾼다. 출하를 넣고 재고를 뺀 것과 같은 트랜잭션에서 부른다. */
    @Transactional
    fun markShipped(salesOrderLineId: Long) {
        val updated = salesOrderMapper.updateLineStatus(salesOrderLineId, OrderLineStatus.PLANNED, OrderLineStatus.SHIPPED)
        if (updated == 0) {
            throw BusinessException(LINE_NOT_PLANNED, listOf("수주 줄 $salesOrderLineId"))
        }
    }

    companion object {
        private const val MAX_WITHIN_DAYS = 31
        private const val ORDER_NO_PREFIX = "SO"
        private const val ORDER_NO_SEQ_LENGTH = 6
        private const val CUSTOMER_PO_NO_INDEX = "UK_SALES_ORDER_CUSTOMER_PO_NO"
        private val ORDER_NO_DATE: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
        private val LINE_ORDER = compareBy<Triple<String, Long, LocalDate>>({ it.first }, { it.second }, { it.third })
    }
}
