package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable

/** 사출기와 조립기. */
@MirrorsTable("equipment")
data class Equipment(
    val equipmentId: Long,
    val lineId: Long,
    /** MQTT 토픽에 쓰는 이름 */
    val equipmentCode: String,
    val equipmentName: String,
    /** 형체력(톤). 조립 설비는 비어 있다 */
    val tonnage: Long?,
)
