package com.minierp.core.mes.workorder.dto.internal

/** 옮긴 작업 때문에 계획에 없던 셋업이 생기는 작업지시(WOC-11). 시각은 고치지 않는다. */
data class SetupAddedDto(
    val workOrderNo: String,
    val equipmentCode: String,
)
