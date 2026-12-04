package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Equipment
import org.apache.ibatis.annotations.Mapper

@Mapper
interface EquipmentMapper {

    /** 설비 전부. 설비 코드의 순서다. */
    fun findAll(): List<Equipment>
}
