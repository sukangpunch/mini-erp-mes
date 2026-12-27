package com.minierp.core.erp.material.mapper

import com.minierp.core.erp.material.domain.MaterialLot
import org.apache.ibatis.annotations.Mapper

@Mapper
interface MaterialLotMapper {

    fun findNextMaterialLotId(): Long

    /** 같은 LOT 번호가 없을 때만 넣는다. 넣었으면 1, 이미 있으면 0 이다. 있는 줄은 고치지 않는다. */
    fun mergeUnreceivedMaterialLot(materialLot: MaterialLot): Int

    /** LOT 번호로 자재 LOT 하나. 없으면 null 이다. */
    fun findMaterialLotByLotNo(lotNo: String): MaterialLot?
}
