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
    ;

    /** 한 번에 내는 칸 수의 상한. 작업지시로 볼 때 늦게 찾은 불량이 있어도 칸은 여기까지만 늘어난다(DTL-04). */
    val maxBucketCount: Int get() = maxWorkDays * HOURS_PER_DAY / hours

    companion object {
        private const val HOURS_PER_DAY = 24
    }
}
