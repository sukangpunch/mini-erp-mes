package com.minierp.core.erp.planning.domain

import com.minierp.core.global.domain.MirrorsTable

/** 계획을 한 번에 하나만 돌게 하는 열쇠. 줄은 하나뿐이고, 값을 담지 않고 잠글 대상으로만 있다. */
@MirrorsTable("planning_lock")
data class PlanningLock(
    val lockName: String,
)
