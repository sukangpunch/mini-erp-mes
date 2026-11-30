package com.minierp.core.production.policy

import com.minierp.core.production.dto.internal.ShiftCycleCountDto
import com.minierp.core.production.dto.internal.ShiftResultDto
import com.minierp.core.quality.dto.internal.ShiftDefectQtyDto

/** 교대마다 센 사이클과 불량에서 실적을 계산한다. 받을 때마다 더하지 않으므로 몇 번을 계산해도 결과가 같다. */
object ResultCalculator {

    /** 찍은 것이 있는 교대마다 한 줄. 사이클이 하나도 없으면 실적이 없다. */
    fun calculate(
        cycles: List<ShiftCycleCountDto>,
        defects: List<ShiftDefectQtyDto>,
        cavityCount: Long,
    ): List<ShiftResultDto> {
        require(cavityCount >= 1) { "칸 수는 1 이상이어야 한다: $cavityCount" }
        if (cycles.isEmpty()) return emptyList()

        val producingShiftIds = cycles.map { it.shiftId }.toSet()
        val lastProducingShiftId = cycles.maxBy { it.lastOccurredAt }.shiftId
        // 찍은 것이 없는 교대에 발견한 불량은 마지막으로 찍은 교대에 넣는다. 그러지 않으면 양품에서 빠지지 않는다
        val strayDefectQty = defects.filter { it.shiftId !in producingShiftIds }.sumOf { it.defectQty }
        val shiftIdToDefectQty = defects.filter { it.shiftId in producingShiftIds }.associate { it.shiftId to it.defectQty }

        return cycles.map { cycle ->
            // 사이클 수와 생산 수량은 같지 않다. 생산 수량 = 사이클 수 × 금형의 칸 수
            val producedQty = cycle.cycleCount * cavityCount
            val defectQty = (shiftIdToDefectQty[cycle.shiftId] ?: 0) + if (cycle.shiftId == lastProducingShiftId) strayDefectQty else 0
            // 불량 기록이 사이클보다 먼저 들어오면 잠깐 불량이 더 많다. 양품은 0 아래로 내리지 않는다
            ShiftResultDto(cycle.shiftId, cycle.cycleCount, producedQty, defectQty, goodQty = maxOf(0, producedQty - defectQty))
        }
    }
}
