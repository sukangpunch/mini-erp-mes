package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Customer
import org.apache.ibatis.annotations.Mapper

@Mapper
interface CustomerMapper {

    fun existsByCustomerId(customerId: Long): Boolean

    /** 고객을 번호 순으로 읽는다. */
    fun findAll(): List<Customer>
}
