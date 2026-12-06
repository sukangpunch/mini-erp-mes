package com.minierp.core.master.service

import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.mapper.ItemMapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 품목 서비스의 로직을 매퍼 없이 확인한다. 스프링도 DB도 띄우지 않는다. */
class ItemServiceUnitTest {

    private val itemMapper = mockk<ItemMapper>()
    private val itemService = ItemService(itemMapper)

    @Nested
    @DisplayName("findByItemCodes - 품목 코드로 품목을 찾아 표로 돌려준다")
    inner class FindByItemCodes {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `찾은 품목을 코드에서 품목으로 가는 표로 돌려주고 없는 코드는 표에 없다`() {
                // given: F-LH 만 있고 NOPE 는 없다
                val finished = Item(1, "F-LH", "사이드 몰딩 LH", ItemType.FINISHED, ItemUnit.EA)
                every { itemMapper.findByItemCodes(setOf("F-LH", "NOPE")) } returns listOf(finished)

                // when
                val itemCodeToItem = itemService.findByItemCodes(listOf("F-LH", "NOPE"))

                // then
                assertThat(itemCodeToItem).containsExactlyEntriesOf(mapOf("F-LH" to finished))
            }

            @Test
            fun `같은 코드가 여러 번 오면 한 번만 찾는다`() {
                // given
                every { itemMapper.findByItemCodes(setOf("F-LH")) } returns emptyList()

                // when
                itemService.findByItemCodes(listOf("F-LH", "F-LH", "F-LH"))

                // then
                verify(exactly = 1) { itemMapper.findByItemCodes(setOf("F-LH")) }
            }

            @Test
            fun `코드가 하나도 없으면 매퍼를 부르지 않고 빈 표를 돌려준다`() {
                // given: 빈 IN 목록은 SQL 문법 오류가 된다. 매퍼까지 가면 안 된다

                // when
                val itemCodeToItem = itemService.findByItemCodes(emptyList())

                // then
                assertThat(itemCodeToItem).isEmpty()
                verify(exactly = 0) { itemMapper.findByItemCodes(any()) }
            }
        }
    }

    @Nested
    @DisplayName("getAll - 품목 목록을 응답으로 돌려준다")
    inner class GetAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 품목을 코드, 이름, 종류로 돌려준다`() {
                // given
                every { itemMapper.findAll(ItemType.FINISHED) } returns
                    listOf(Item(1, "F-LH", "사이드 몰딩 LH", ItemType.FINISHED, ItemUnit.EA))

                // when
                val items = itemService.getAll(ItemType.FINISHED)

                // then
                assertThat(items.map { Triple(it.itemCode, it.itemName, it.itemType) })
                    .containsExactly(Triple("F-LH", "사이드 몰딩 LH", ItemType.FINISHED))
            }
        }
    }
}
