package com.minierp.core.master.mapper

import com.minierp.core.master.dto.internal.SemiComponentDto
import org.apache.ibatis.annotations.Mapper

@Mapper
interface BomMapper {

    /** 상위 품목에 들어가는 하위 품목 가운데 성형품만. 원자재는 계획이 보지 않는다. */
    fun findSemiComponents(parentItemId: Long): List<SemiComponentDto>
}
