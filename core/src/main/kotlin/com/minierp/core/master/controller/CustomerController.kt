package com.minierp.core.master.controller

import com.minierp.core.master.dto.response.CustomerResponse
import com.minierp.core.master.service.CustomerService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/master/customers")
class CustomerController(
    private val customerService: CustomerService,
) {

    /** 고객 목록. 수주를 넣는 화면에서 고객을 고른다. */
    @GetMapping
    fun getAll(): List<CustomerResponse> = customerService.getAll()
}
