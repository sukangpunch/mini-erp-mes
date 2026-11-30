package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable

/** 교대. 주간(06 ~ 18시)과 야간(18시 ~ 다음 날 06시). 실적에 어느 교대의 것인지를 붙이는 데 쓴다. */
@MirrorsTable("shift")
data class Shift(
    val shiftId: Long,
    val shiftName: String,
    /** 시:분. 예: 06:00 */
    val startTime: String,
    /** 시:분. 야간은 시작보다 작아 자정을 넘긴다 */
    val endTime: String,
)
