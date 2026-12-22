package com.minierp.core.mes.workorder.dto.internal

/** 한 설비에서 어느 시각의 바로 앞이나 바로 뒤 작업지시. 금형이 바뀌어 셋업이 생기는지 볼 때 쓴다(WOC-11). */
data class NeighborWorkDto(
    val workOrderNo: String,
    val moldId: Long,
)
