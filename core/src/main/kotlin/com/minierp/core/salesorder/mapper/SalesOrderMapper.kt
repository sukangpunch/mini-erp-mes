package com.minierp.core.salesorder.mapper

import com.minierp.core.salesorder.domain.SalesOrder
import com.minierp.core.salesorder.dto.internal.SalesOrderHeadDto
import com.minierp.core.salesorder.dto.internal.SalesOrderLineDto
import com.minierp.core.salesorder.dto.internal.SalesOrderLineInsertDto
import com.minierp.core.salesorder.dto.internal.SalesOrderSummaryDto
import org.apache.ibatis.annotations.Mapper

@Mapper
interface SalesOrderMapper {

    /** 수주의 줄 번호를 시퀀스에서 먼저 받는다. 수주번호를 이 번호로 만들고, 줄도 이 번호를 가리킨다. */
    fun findNextSalesOrderId(): Long

    fun insertSalesOrder(salesOrder: SalesOrder)

    /** 줄 여러 개를 문장 하나로 넣는다. */
    fun insertSalesOrderLines(lines: List<SalesOrderLineInsertDto>)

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
}
