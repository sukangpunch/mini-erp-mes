package com.minierp.core.master.mapper

import org.apache.ibatis.annotations.Mapper

@Mapper
interface CustomerMapper {

    fun existsByCustomerId(customerId: Long): Boolean
}
