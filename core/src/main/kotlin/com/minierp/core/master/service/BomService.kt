package com.minierp.core.master.service

import com.minierp.core.master.dto.internal.SemiComponentDto
import com.minierp.core.master.mapper.BomMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class BomService(
    private val bomMapper: BomMapper,
) {

    /** 완제품에 들어가는 성형품들. 원자재는 들어 있지 않다. */
    @Transactional(readOnly = true)
    fun findSemiComponents(parentItemId: Long): List<SemiComponentDto> = bomMapper.findSemiComponents(parentItemId)
}
