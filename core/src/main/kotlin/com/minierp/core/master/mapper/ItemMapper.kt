package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ItemMapper {

    /** 품목 코드 여러 개로 품목을 찾는다. 없는 코드는 결과에서 빠진다. */
    fun findByItemCodes(itemCodes: Collection<String>): List<Item>

    /** 품목을 코드 순으로 읽는다. 종류가 null 이면 모두 읽는다. */
    fun findAll(itemType: ItemType?): List<Item>
}
