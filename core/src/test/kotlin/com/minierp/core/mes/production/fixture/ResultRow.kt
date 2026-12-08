package com.minierp.core.mes.production.fixture

import java.time.LocalDate

/** 테스트가 확인하려고 읽는 생산실적 한 줄. 어느 품목의 어느 작업일, 어느 교대에 몇 번 찍어 몇 개가 양품인가. */
data class ResultRow(
    val itemCode: String,
    val workDate: LocalDate,
    val shiftName: String,
    val cycleCount: Long,
    val producedQty: Long,
    val defectQty: Long,
    val goodQty: Long,
    val status: String,
)
