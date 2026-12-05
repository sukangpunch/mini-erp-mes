package com.minierp.core.master.dto.response

import com.minierp.core.master.domain.Customer

/** 선택 목록에 쓰는 고객. 수주를 넣을 때 번호를 보낸다. */
data class CustomerResponse(
    val customerId: Long,
    val customerName: String,
) {
    companion object {
        fun from(customer: Customer) = CustomerResponse(customer.customerId, customer.customerName)
    }
}
