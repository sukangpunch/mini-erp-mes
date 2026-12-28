package com.minierp.core.master.service

import com.minierp.core.master.dto.internal.MoldEquipmentOptionDto
import com.minierp.core.master.mapper.MoldMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class MoldService(
    private val moldMapper: MoldMapper,
) {

    /** 그 품목을 만드는 금형(조립이면 받침대) 가운데 정비 중이 아닌 것의 수. */
    @Transactional(readOnly = true)
    fun countAvailable(itemId: Long): Long = moldMapper.countAvailableByItemId(itemId)

    /** 금형이 한 사이클에 찍는 개수. 생산 수량 = 사이클 수 × 이 값이다. */
    @Transactional(readOnly = true)
    fun findCavityCount(moldId: Long): Long = checkNotNull(moldMapper.findCavityCount(moldId)) { "금형이 없다: $moldId" }

    /** 쓸 수 있는 금형과 그것을 올릴 수 있는 설비의 조합. 올릴 설비가 없는 금형은 나오지 않는다. */
    @Transactional(readOnly = true)
    fun findOptions(itemId: Long): List<MoldEquipmentOptionDto> = moldMapper.findOptionsByItemId(itemId)

    /** 금형 코드의 번호. 없으면 null 이다. 문서의 이름표를 번호로 바꿀 때 쓴다. */
    @Transactional(readOnly = true)
    fun findIdByCode(moldCode: String): Long? = moldMapper.findIdByMoldCode(moldCode)
}
