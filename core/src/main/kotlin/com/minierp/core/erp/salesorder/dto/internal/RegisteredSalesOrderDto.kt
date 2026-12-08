package com.minierp.core.erp.salesorder.dto.internal

/**
 * 등록의 결과.
 *
 * @param created 새로 저장했으면 참. 같은 고객의 같은 발주번호가 같은 내용으로 다시 와서 이미 있는 수주를 돌려주는 것이면 거짓
 */
data class RegisteredSalesOrderDto(
    val orderNo: String,
    val created: Boolean,
)
