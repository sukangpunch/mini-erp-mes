package com.minierp.core.master.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.domain.Item
import com.minierp.core.master.domain.ItemType
import com.minierp.core.master.domain.ItemUnit
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.BadSqlGrammarException
import org.springframework.transaction.annotation.Transactional

/** 품목 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ItemMapperTest {

    @Autowired
    lateinit var itemMapper: ItemMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findByItemCodes - 품목 코드 여러 개로 품목을 찾는다")
    inner class FindByItemCodes {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `코드로 찾으면 종류와 단위까지 도메인 타입으로 읽는다`() {
                // given
                val finishedId = masterFixture.완제품("F-LH", "사이드 몰딩 LH")
                val rawId = masterFixture.원자재("R-RESIN", "수지")

                // when
                val items = itemMapper.findByItemCodes(listOf("F-LH", "R-RESIN"))

                // then
                assertThat(items).containsExactlyInAnyOrder(
                    Item(finishedId, "F-LH", "사이드 몰딩 LH", ItemType.FINISHED, ItemUnit.EA),
                    Item(rawId, "R-RESIN", "수지", ItemType.RAW, ItemUnit.KG),
                )
            }

            @Test
            fun `없는 코드는 결과에서 빠지고 찾지 않은 품목은 나오지 않는다`() {
                // given
                masterFixture.완제품("F-LH")
                masterFixture.완제품("F-RH")

                // when
                val items = itemMapper.findByItemCodes(listOf("F-LH", "NOPE"))

                // then
                assertThat(items.map { it.itemCode }).containsExactly("F-LH")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `코드가 하나도 없으면 IN 목록이 비어 문법 오류가 난다`() {
                // given: 그래서 ItemService 가 빈 목록을 매퍼로 넘기지 않는다

                // when & then
                assertThatThrownBy { itemMapper.findByItemCodes(emptyList()) }
                    .isInstanceOf(BadSqlGrammarException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findAll - 품목을 코드 순으로 읽는다")
    inner class FindAll {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `종류가 없으면 모든 품목을, 있으면 그 종류만 코드 순으로 읽는다`() {
                // given
                masterFixture.완제품("F-RH")
                masterFixture.반제품("S-LH")
                masterFixture.완제품("F-LH")

                // when
                val all = itemMapper.findAll(null)
                val finished = itemMapper.findAll(ItemType.FINISHED)

                // then
                assertThat(all.map(Item::itemCode)).containsExactly("F-LH", "F-RH", "S-LH")
                assertThat(finished.map(Item::itemCode)).containsExactly("F-LH", "F-RH")
            }
        }
    }
}
