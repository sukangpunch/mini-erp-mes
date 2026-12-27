package com.minierp.core.mes.material.mapper

import com.minierp.core.mes.material.domain.MaterialCharge
import com.minierp.core.mes.material.dto.internal.MaterialChargeLineDto
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface MaterialChargeMapper {

    fun findNextMaterialChargeId(): Long

    /** 같은 설비, 같은 순번이 없을 때만 넣는다. 넣었으면 1, 이미 있으면 0 이다. 있는 줄은 고치지 않는다(COL-01, COL-02). */
    fun mergeMaterialCharge(materialCharge: MaterialCharge): Int

    /** 설비와 순번으로 투입 하나. 없으면 null 이다. */
    fun findMaterialChargeByChargeSeq(
        equipmentId: Long,
        chargeSeq: Long,
    ): MaterialCharge?

    /**
     * 그 설비에 [from, to) 안에 부은 투입과, 자재마다 from 전의 마지막 투입 하나를 LOT 와 입고와 함께 읽는다(MCH-02, MCH-03).
     * 부은 시각, 같으면 순번의 순서다.
     */
    fun findMaterialChargeLines(
        equipmentId: Long,
        lookbackFrom: LocalDateTime,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<MaterialChargeLineDto>
}
