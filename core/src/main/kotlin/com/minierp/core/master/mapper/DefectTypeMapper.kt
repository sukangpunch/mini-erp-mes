package com.minierp.core.master.mapper

import org.apache.ibatis.annotations.Mapper

@Mapper
interface DefectTypeMapper {

    /** 그 코드의 불량 유형이 있는가. 불량 유형은 코드가 기본 키다. */
    fun existsByCode(defectTypeCode: String): Boolean
}
