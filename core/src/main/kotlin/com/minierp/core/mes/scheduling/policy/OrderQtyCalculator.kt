package com.minierp.core.mes.scheduling.policy

import java.math.BigDecimal
import java.math.RoundingMode

/** 지시 수량의 계산. 불량이 날 것을 감안해 필요한 양품보다 더 만든다. */
object OrderQtyCalculator {

    /** 지시 수량 = 필요 수량 ÷ 예상 수율을 올림, 다시 금형의 칸 수의 배수로 올림. */
    fun calculate(
        requiredQty: Long,
        expectedYield: BigDecimal,
        cavityCount: Long,
    ): Long {
        require(requiredQty > 0) { "필요 수량은 0보다 커야 한다: $requiredQty" }
        require(expectedYield > BigDecimal.ZERO && expectedYield <= BigDecimal.ONE) { "예상 수율은 0보다 크고 1 이하여야 한다: $expectedYield" }
        require(cavityCount >= 1) { "칸 수는 1 이상이어야 한다: $cavityCount" }

        // Double 로 나누면 980 ÷ 0.98 이 1000 을 조금 넘어 1001 로 올려진다. 십진수로 정확히 나눈다
        val yieldAdjusted = BigDecimal.valueOf(requiredQty).divide(expectedYield, 0, RoundingMode.CEILING).longValueExact()

        // 사이클 한 번에 칸 수만큼 나오므로 칸 수의 배수로만 만들 수 있다
        return (yieldAdjusted + cavityCount - 1) / cavityCount * cavityCount
    }
}
