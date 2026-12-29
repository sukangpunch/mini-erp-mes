package com.minierp.core.master.service

import com.minierp.core.master.mapper.DefectTypeMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class DefectTypeService(
    private val defectTypeMapper: DefectTypeMapper,
) {

    /** 그 코드의 불량 유형이 있는가. 문서의 이름표와 검색 조건을 확인할 때 쓴다. */
    @Transactional(readOnly = true)
    fun exists(defectTypeCode: String): Boolean = defectTypeMapper.existsByCode(defectTypeCode)
}
