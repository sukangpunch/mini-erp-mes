package com.minierp.core.erp.salesorder.controller

import com.minierp.core.erp.salesorder.dto.request.RegisterSalesOrderRequest
import com.minierp.core.erp.salesorder.dto.response.SalesOrderPageResponse
import com.minierp.core.erp.salesorder.dto.response.SalesOrderResponse
import com.minierp.core.erp.salesorder.facade.SalesOrderFacade
import com.minierp.core.erp.salesorder.service.SalesOrderService
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/erp/sales-orders")
class SalesOrderController(
    private val salesOrderFacade: SalesOrderFacade,
    private val salesOrderService: SalesOrderService,
) {

    /**
     * 수주를 등록한다. 새로 저장했으면 201, 같은 고객의 같은 발주번호가 같은 내용으로 다시 온 것이면 200 으로
     * 이미 있는 수주를 돌려준다. 어느 쪽이든 본문은 같은 모양이다.
     */
    @PostMapping
    fun register(
        @Valid @RequestBody request: RegisterSalesOrderRequest,
    ): ResponseEntity<SalesOrderResponse> {
        val registered = salesOrderFacade.register(request)
        val status = if (registered.created) HttpStatus.CREATED else HttpStatus.OK

        return ResponseEntity.status(status).body(salesOrderService.get(registered.orderNo))
    }

    @GetMapping("/{orderNo}")
    fun get(
        @PathVariable orderNo: String,
    ): SalesOrderResponse = salesOrderService.get(orderNo)

    @GetMapping
    fun getPage(
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "0 이상이어야 합니다") page: Int,
        @RequestParam(defaultValue = "20")
        @Min(value = 1, message = "1 이상이어야 합니다")
        @Max(value = MAX_PAGE_SIZE, message = "{value} 이하여야 합니다")
        size: Int,
    ): SalesOrderPageResponse = salesOrderService.getPage(page, size)

    companion object {
        private const val MAX_PAGE_SIZE = 100L
    }
}
