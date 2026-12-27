package com.minierp.core.erp.material.service

import com.minierp.core.erp.material.domain.MaterialLot
import com.minierp.core.erp.material.mapper.MaterialLotMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class MaterialLotService(
    private val materialLotMapper: MaterialLotMapper,
) {

    /**
     * LOT 번호의 LOT 를 돌려준다. 처음 보는 번호면 주문과 입고 없이 번호와 품목만 적어 만든다(COL-07).
     * 이미 있는 LOT 의 자재가 다른지는 보지 않는다. 부르는 쪽이 본다.
     */
    @Transactional
    fun findOrCreateUnreceived(
        lotNo: String,
        itemId: Long,
    ): MaterialLot {
        // 대부분의 투입은 이미 본 LOT 라 먼저 찾아 번호를 헛되이 받지 않는다
        materialLotMapper.findMaterialLotByLotNo(lotNo)?.let { return it }

        // 사이에 다른 쪽이 넣었으면 넣기는 0 줄이고, 다시 읽어 그 줄을 쓴다
        materialLotMapper.mergeUnreceivedMaterialLot(MaterialLot(materialLotMapper.findNextMaterialLotId(), lotNo, itemId, null, null, null, null))
        return checkNotNull(materialLotMapper.findMaterialLotByLotNo(lotNo)) { "넣었는데 LOT 가 없다: $lotNo" }
    }
}
