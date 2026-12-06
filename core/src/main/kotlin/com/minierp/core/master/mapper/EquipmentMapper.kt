package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Equipment
import org.apache.ibatis.annotations.Mapper

@Mapper
interface EquipmentMapper {

    /** 설비 전부. 설비 코드의 순서다. */
    fun findAll(): List<Equipment>

    /** 설비 코드(eq01)의 줄 번호. 없으면 null 이다. */
    fun findIdByEquipmentCode(equipmentCode: String): Long?
}
