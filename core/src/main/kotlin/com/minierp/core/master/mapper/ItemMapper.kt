package com.minierp.core.master.mapper

import com.minierp.core.master.domain.Item
import org.apache.ibatis.annotations.Mapper

@Mapper
interface ItemMapper {

    /** 품목 코드 여러 개로 품목을 찾는다. 없는 코드는 결과에서 빠진다. */
    fun findByItemCodes(itemCodes: Collection<String>): List<Item>
}
