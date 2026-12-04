package com.minierp.core.master.service

import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.mapper.EquipmentMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class EquipmentService(
    private val equipmentMapper: EquipmentMapper,
) {

    /** 설비 전부. 등록된 모든 설비에 작업지시 목록을 건다(PUB-02). */
    @Transactional(readOnly = true)
    fun findAll(): List<Equipment> = equipmentMapper.findAll()
}
