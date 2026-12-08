package com.minierp.core.erp.salesorder.dto.request

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import java.time.LocalDate

data class RegisterSalesOrderLineRequest(
    @field:NotBlank(message = "품목 코드는 꼭 있어야 합니다")
    val itemCode: String?,

    // 스키마는 수량이 0보다 큰지를 막지 않는다. 여기서 막는다
    @field:NotNull(message = "수량은 꼭 있어야 합니다")
    @field:Positive(message = "수량은 0보다 커야 합니다")
    // DB 의 칸이 NUMBER(12) 다. 넘는 값을 여기서 막지 않으면 넣을 때 Oracle 의 오류가 그대로 나간다
    @field:Max(value = MAX_ORDER_QTY, message = "수량은 {value}까지입니다")
    val orderQty: Long?,

    @field:NotNull(message = "납기는 꼭 있어야 합니다")
    val dueDate: LocalDate?,
) {
    companion object {
        const val MAX_ORDER_QTY = 999_999_999_999L
    }
}
