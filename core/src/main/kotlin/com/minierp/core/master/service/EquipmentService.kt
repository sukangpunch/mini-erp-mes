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

    /** 설비 코드의 줄 번호. 설비가 보낸 메시지는 코드로 설비를 가리킨다. 없으면 null 이다. */
    @Transactional(readOnly = true)
    fun findIdByCode(equipmentCode: String): Long? = equipmentMapper.findIdByEquipmentCode(equipmentCode)
}
