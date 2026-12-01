package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Shift
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ShiftMapper {

    /** 교대 전부. 시작하는 시각의 순서다. */
    fun findAll(): List<Shift>
}
