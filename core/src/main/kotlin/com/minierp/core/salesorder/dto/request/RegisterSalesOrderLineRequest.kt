package com.minierp.core.salesorder.dto.request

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
    val orderQty: Long?,

    @field:NotNull(message = "납기는 꼭 있어야 합니다")
    val dueDate: LocalDate?,
)
