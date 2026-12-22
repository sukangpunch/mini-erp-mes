package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDate

/** 사출을 옮겨 성형품을 기다리게 되는 조립 작업지시(WOC-03). */
data class WaitingAssemblyDto(
    val workOrderNo: String,
    val equipmentCode: String,
    val workDate: LocalDate,
)
