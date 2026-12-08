package com.minierp.core.mes.production.policy

import com.minierp.core.mes.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.mes.production.dto.internal.ShiftResultDto
import com.minierp.core.mes.quality.dto.internal.ShiftDefectQtyDto

/** 교대마다 센 사이클과 불량에서 실적을 계산한다. 받을 때마다 더하지 않으므로 몇 번을 계산해도 결과가 같다. */
object ResultCalculator {

    /**
     * 찍은 것이 있는 교대마다 한 줄. 사이클이 하나도 없으면 실적이 없다.
     * 양품의 합은 만든 수량의 합에서 불량의 합을 뺀 것과 같다. 가장 앞의 교대에서 불량이 넘칠 때(사이클이 늦게 들어옴)만
     * 그 교대의 양품을 0 에서 멈추고 뒤의 교대의 양품에서 빼지 않는다(RES-02-8).
     */
    fun calculate(
        cycles: List<ShiftCycleCountDto>,
        defects: List<ShiftDefectQtyDto>,
        cavityCount: Long,
    ): List<ShiftResultDto> {
        require(cavityCount >= 1) { "칸 수는 1 이상이어야 한다: $cavityCount" }
        if (cycles.isEmpty()) return emptyList()

        // 찍힌 순서로 놓는다. 넘치는 불량을 앞의 교대로 넘기려면 순서가 있어야 한다
        val shifts = cycles.sortedBy { it.lastOccurredAt }.map { checkNotNull(it.shiftId) { "교대가 정해지지 않은 사이클이 있다" } }
        val shiftIdToCycleCount = cycles.associate { it.shiftId to it.cycleCount }
        val shiftIdToDefectQty = defectQtyByProducingShift(shifts, defects)

        // 뒤의 교대부터 본다. 그 교대가 찍은 것보다 많은 불량은 앞의 교대에서 찍은 것의 불량이다
        var carriedDefectQty = 0L
        val results = shifts.reversed().mapIndexed { index, shiftId ->
            val cycleCount = shiftIdToCycleCount.getValue(shiftId)
            // 사이클 수와 생산 수량은 같지 않다. 생산 수량 = 사이클 수 × 금형의 칸 수
            val producedQty = cycleCount * cavityCount
            val detectedQty = (shiftIdToDefectQty[shiftId] ?: 0) + carriedDefectQty
            val isEarliest = index == shifts.lastIndex
            // 넘길 앞의 교대가 없으면 불량은 있는 그대로 두고 양품만 0 에서 멈춘다. 사이클이 마저 들어오면 맞춰진다
            val defectQty = if (isEarliest) detectedQty else minOf(detectedQty, producedQty)
            carriedDefectQty = detectedQty - defectQty
            ShiftResultDto(shiftId, cycleCount, producedQty, defectQty, goodQty = maxOf(0, producedQty - defectQty))
        }
        return results.reversed()
    }

    // 찍은 것이 없는 교대에 발견했거나 교대를 정하지 못한 불량은 마지막으로 찍은 교대에 넣는다. 그러지 않으면 양품에서 빠지지 않는다
    private fun defectQtyByProducingShift(
        shifts: List<Long>,
        defects: List<ShiftDefectQtyDto>,
    ): Map<Long, Long> {
        val shiftIdToDefectQty = mutableMapOf<Long, Long>()
        defects.forEach {
            val shiftId = it.shiftId?.takeIf { id -> id in shifts } ?: shifts.last()
            shiftIdToDefectQty.merge(shiftId, it.defectQty, Long::plus)
        }
        return shiftIdToDefectQty
    }
}
