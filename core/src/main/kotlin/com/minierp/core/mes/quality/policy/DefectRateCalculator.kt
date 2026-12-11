package com.minierp.core.mes.quality.policy

import com.minierp.core.mes.quality.dto.internal.DefectSummaryLineDto
import com.minierp.core.mes.quality.dto.internal.DefectSummaryRowDto
import java.math.BigDecimal
import java.math.RoundingMode

/** 불량 요약의 묶음 하나에서 비율을 낸다. 불량률 = 불량 ÷ 만든 수량, 차이 = 불량률 - 예상 불량률(DEF-02, DEF-03). */
object DefectRateCalculator {

    private const val RATE_SCALE = 4
    private const val QTY_SCALE = 1

    fun calculate(row: DefectSummaryRowDto): DefectSummaryLineDto {
        val produced = row.producedQty.takeIf { it > 0 }?.let(BigDecimal::valueOf)
        val expected = row.expectedDefectQty

        return DefectSummaryLineDto(
            groupKey = row.groupKey,
            groupName = row.groupName,
            producedQty = row.producedQty,
            defectQty = row.defectQty,
            defectRate = produced?.let { rateOf(BigDecimal.valueOf(row.defectQty), it) },
            // 만든 수량이 0 이면 예상도 견줄 수 없어 비율과 함께 비운다
            expectedDefectQty = produced?.let { expected?.setScale(QTY_SCALE, RoundingMode.HALF_UP) },
            expectedDefectRate = produced?.let { p -> expected?.let { rateOf(it, p) } },
            // 반올림한 두 비율을 빼면 끝자리가 어긋나므로 수량의 차를 한 번만 나눈다
            rateGap = produced?.let { p -> expected?.let { rateOf(BigDecimal.valueOf(row.defectQty).subtract(it), p) } },
            startupScrapQty = row.startupScrapQty,
        )
    }

    private fun rateOf(
        qty: BigDecimal,
        produced: BigDecimal,
    ): BigDecimal = qty.divide(produced, RATE_SCALE, RoundingMode.HALF_UP)
}
