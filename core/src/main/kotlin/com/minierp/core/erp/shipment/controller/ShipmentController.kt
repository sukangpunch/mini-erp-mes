package com.minierp.core.erp.shipment.controller

import com.minierp.core.erp.shipment.dto.response.ShipmentPageResponse
import com.minierp.core.erp.shipment.service.ShipmentService
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/erp/shipments")
class ShipmentController(
    private val shipmentService: ShipmentService,
) {

    /** 출하 목록의 한 쪽. 최근에 보낸 것부터다(INV-04). */
    @GetMapping
    fun getPage(
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "0 이상이어야 합니다") page: Int,
        @RequestParam(defaultValue = "20")
        @Min(value = 1, message = "1 이상이어야 합니다")
        @Max(value = MAX_PAGE_SIZE, message = "{value} 이하여야 합니다")
        size: Int,
    ): ShipmentPageResponse = shipmentService.getPage(page, size)

    companion object {
        private const val MAX_PAGE_SIZE = 100L
    }
}
