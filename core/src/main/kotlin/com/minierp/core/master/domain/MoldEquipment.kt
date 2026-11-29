package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal

/** 어느 금형을 어느 설비에 올릴 수 있는가. 표준 사이클 타임은 이 조합에 붙는다. */
@MirrorsTable("mold_equipment")
data class MoldEquipment(
    val moldId: Long,
    val equipmentId: Long,
    val stdCycleTimeSec: BigDecimal,
)
