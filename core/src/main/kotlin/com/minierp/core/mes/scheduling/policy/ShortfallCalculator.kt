package com.minierp.core.mes.scheduling.policy

import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDateTime

/** 모자란 생산오더에 이어 붙일 수량의 계산(production-result.md 의 RES-11). */
object ShortfallCalculator {

    // 초를 밀리초로 바꿀 때 소수점을 옮기는 자리 수
    private const val SECOND_TO_MILLIS_SCALE = 3

    /**
     * 작업지시가 from 부터 작업일이 끝나는 until 까지 고장 없이 최대 속도로 더 찍을 수 있는 수량. 지시에서 남은 수량을 넘지 않는다.
     *
     * @param remainingQty 지시 수량 - 지금까지 만든 수량
     */
    fun expectedQty(
        remainingQty: Long,
        from: LocalDateTime,
        until: LocalDateTime,
        cavityCount: Long,
        cycleTimeSec: BigDecimal,
    ): Long {
        if (remainingQty <= 0 || !from.isBefore(until)) return 0

        val cycleMillis = cycleTimeSec.movePointRight(SECOND_TO_MILLIS_SCALE).longValueExact()
        val cycles = Duration.between(from, until).toMillis() / cycleMillis
        return minOf(remainingQty, cycles * cavityCount)
    }

    /**
     * 모자란 양품 ÷ 금형의 예상 수율을 칸 수의 배수로 올린 지시 수량. 모자라지 않으면 0 이다.
     * 남은 1시간의 예상은 모두 양품으로 센다. 빗나가 모자란 몫은 다음 날 05:00 계획이 다시 붙인다.
     */
    fun appendQty(
        requiredQty: Long,
        goodQty: Long,
        expectedQty: Long,
        expectedYield: BigDecimal,
        cavityCount: Long,
    ): Long {
        val shortQty = requiredQty - goodQty - expectedQty
        return if (shortQty <= 0) 0 else OrderQtyCalculator.calculate(shortQty, expectedYield, cavityCount)
    }
}
