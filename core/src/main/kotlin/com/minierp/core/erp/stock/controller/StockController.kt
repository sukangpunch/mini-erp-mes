package com.minierp.core.erp.stock.controller

import com.minierp.core.erp.stock.dto.response.ProductStockResponse
import com.minierp.core.erp.stock.service.StockService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/erp/stock")
class StockController(
    private val stockService: StockService,
) {

    /** 완제품과 성형품의 모든 품목을 0 인 것까지 장부 그대로 돌려준다(INV-02, INV-03). 품목 수가 적어 쪽을 나누지 않는다. */
    @GetMapping
    fun getProductStocks(): List<ProductStockResponse> = stockService.getProductStocks()
}
