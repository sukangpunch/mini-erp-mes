package com.minierp.core.mes.quality.domain

/**
 * 불량 시간대의 칸 크기(DTL-02). 칸은 작업일의 시작(06시)부터 hours 시간씩이라 교대 칸은 06~18시와 18~06시가 된다.
 * maxWorkDays 는 한 번에 볼 수 있는 작업일의 수다(DTL-08).
 */
enum class DefectBucket(
    val hours: Int,
    val maxWorkDays: Int,
) {
    HOUR(1, 7),
    SHIFT(12, 31),
}
