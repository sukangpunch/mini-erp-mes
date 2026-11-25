package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable

/** 고객. 완제품을 주문하는 회사. */
@MirrorsTable("customer")
data class Customer(
    val customerId: Long,
    val customerName: String,
)
