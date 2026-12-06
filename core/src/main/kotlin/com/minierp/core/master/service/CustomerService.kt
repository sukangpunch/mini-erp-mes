package com.minierp.core.master.service

import com.minierp.core.master.dto.response.CustomerResponse
import com.minierp.core.master.mapper.CustomerMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CustomerService(
    private val customerMapper: CustomerMapper,
) {

    @Transactional(readOnly = true)
    fun exists(customerId: Long): Boolean = customerMapper.existsByCustomerId(customerId)

    @Transactional(readOnly = true)
    fun getAll(): List<CustomerResponse> = customerMapper.findAll().map(CustomerResponse::from)
}
