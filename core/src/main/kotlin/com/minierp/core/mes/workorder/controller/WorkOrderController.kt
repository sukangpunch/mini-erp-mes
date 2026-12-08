package com.minierp.core.mes.workorder.controller

import com.minierp.core.mes.workorder.dto.response.WorkOrderPageResponse
import com.minierp.core.mes.workorder.service.WorkOrderService
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/mes/work-orders")
class WorkOrderController(
    private val workOrderService: WorkOrderService,
) {

    /** 작업지시 목록의 한 쪽. 시작이 늦은 것부터. 설비와 날짜로 거르는 것은 화면이 필요할 때 더한다. */
    @GetMapping
    fun getPage(
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "0 이상이어야 합니다") page: Int,
        @RequestParam(defaultValue = "20")
        @Min(value = 1, message = "1 이상이어야 합니다")
        @Max(value = MAX_PAGE_SIZE, message = "{value} 이하여야 합니다")
        size: Int,
    ): WorkOrderPageResponse = workOrderService.getPage(page, size)

    companion object {
        private const val MAX_PAGE_SIZE = 100L
    }
}
