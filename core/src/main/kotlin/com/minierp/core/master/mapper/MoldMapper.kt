package com.minierp.core.master.mapper

import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import org.apache.ibatis.annotations.Mapper

@Mapper
interface MoldMapper {

    /** 그 품목을 만드는 금형 가운데 정비 중이 아닌 것의 수. 받침대도 금형으로 센다. */
    fun countAvailableByItemId(itemId: Long): Long

    /** 금형이 한 사이클에 찍는 개수. 없는 금형이면 null 이다. */
    fun findCavityCount(moldId: Long): Long?

    /** 금형(조립이면 받침대) 코드의 번호. 없는 코드면 null 이다. */
    fun findIdByMoldCode(moldCode: String): Long?

    /** 쓸 수 있는 금형마다, 올릴 수 있는 설비마다 한 줄. 금형 코드와 설비 코드의 순서다. */
    fun findOptionsByItemId(itemId: Long): List<MoldEquipmentOptionDto>
}
