package com.minierp.core.salesorder.dto.request

import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 수주 등록 요청.
 *
 * 꼭 있어야 하는 칸도 타입에 ? 를 붙였다. ? 가 없으면 값이 빠졌을 때 JSON 을 읽는 단계에서 실패해
 * "어느 칸이 빠졌다"를 알려 줄 수 없다. ? 를 붙이고 검증 애노테이션으로 막으면 칸의 이름과 이유가 응답에 나간다.
 */
data class RegisterSalesOrderRequest(
    @field:NotNull(message = "고객은 꼭 있어야 합니다")
    val customerId: Long?,

    /** 고객 발주번호. 없으면 다시 온 주문인지 알아볼 수 없다 */
    @field:Size(max = 50, message = "고객 발주번호는 50자까지입니다")
    val customerPoNo: String?,

    /** 주문한 시각. 없으면 core 의 시계로 채운다. 시뮬레이터는 가상 시계의 시각을 보낸다 */
    val orderedAt: LocalDateTime?,

    @field:NotEmpty(message = "줄이 하나 이상 있어야 합니다")
    @field:Valid
    val lines: List<RegisterSalesOrderLineRequest>?,
)
