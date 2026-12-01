package com.minierp.core.master.service

import com.minierp.core.master.domain.Shift
import com.minierp.core.master.mapper.ShiftMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ShiftService(
    private val shiftMapper: ShiftMapper,
) {

    /** 교대 전부. 교대가 끝났는지를 그 시각으로 판정한다. */
    @Transactional(readOnly = true)
    fun findAll(): List<Shift> = shiftMapper.findAll()
}
