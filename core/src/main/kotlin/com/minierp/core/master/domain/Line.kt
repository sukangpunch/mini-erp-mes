package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable

/** 사출 라인과 조립 라인. 설비가 하나의 라인에 속한다. */
@MirrorsTable("line")
data class Line(
    val lineId: Long,
    val lineName: String,
    val lineType: LineType,
)
