package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Line
import org.apache.ibatis.annotations.Mapper

@Mapper
interface LineMapper {

    /** 라인 전부. 줄 번호의 순서이고, 공장 화면의 줄 순서가 된다(SCR-04). */
    fun findAll(): List<Line>
}
