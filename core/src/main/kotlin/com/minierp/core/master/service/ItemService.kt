package com.minierp.core.master.service

import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.dto.response.ItemResponse
import com.minierp.core.master.mapper.ItemMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ItemService(
    private val itemMapper: ItemMapper,
) {

    /** 품목 코드로 품목을 찾아 코드에서 품목으로 가는 표로 돌려준다. 없는 코드는 표에 없다. */
    @Transactional(readOnly = true)
    fun findByItemCodes(itemCodes: Collection<String>): Map<String, Item> {
        if (itemCodes.isEmpty()) return emptyMap()

        return itemMapper.findByItemCodes(itemCodes.toSet()).associateBy { it.itemCode }
    }

    /** 품목 목록. 종류가 null 이면 모두 돌려준다. */
    @Transactional(readOnly = true)
    fun getAll(itemType: ItemType?): List<ItemResponse> = itemMapper.findAll(itemType).map(ItemResponse::from)
}
