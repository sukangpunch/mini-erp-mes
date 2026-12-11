package com.minierp.core.erp.stock.controller

import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional

/**
 * 재고 조회 API를 입구에서 끝까지 실제 Oracle 에서 확인한다(INV-02, INV-03).
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StockControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Nested
    @DisplayName("GET /api/erp/stock - 완제품과 성형품의 재고를 본다")
    inner class GetProductStocks {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `모든 완제품과 성형품을 장부의 현재고, 예약, 쓸 수 있는 수로 돌려주고 원자재는 넣지 않는다`() {
                // given: INV-02-2. 성형품 103개 가운데 100개가 수주 줄 몫으로 잡혔고, 완제품은 한 번도 들고 나지 않았다
                masterFixture.완제품("F-BM1-LH", "벨트라인 몰딩 LH")
                val semiId = masterFixture.반제품("S-BM1-LH", "벨트라인 몰딩 LH 성형품")
                masterFixture.원자재("R-RESIN")
                stockFixture.재고(semiId, onHandQty = 103, reservedQty = 100)

                // when
                val result = mvc.get().uri("/api/erp/stock").exchange()

                // then
                assertThat(result).hasStatusOk()
                val json = assertThat(result).bodyJson()
                json.extractingPath("$[?(@.itemCode == 'R-RESIN')]").asArray().isEmpty()
                json.extractingPath("$[?(@.itemCode == 'F-BM1-LH')].itemType").asArray().containsExactly("FINISHED")
                json.extractingPath("$[?(@.itemCode == 'F-BM1-LH')].onHandQty").asArray().containsExactly(0)
                json.extractingPath("$[?(@.itemCode == 'S-BM1-LH')].itemName").asArray().containsExactly("벨트라인 몰딩 LH 성형품")
                json.extractingPath("$[?(@.itemCode == 'S-BM1-LH')].onHandQty").asArray().containsExactly(103)
                json.extractingPath("$[?(@.itemCode == 'S-BM1-LH')].reservedQty").asArray().containsExactly(100)
                json.extractingPath("$[?(@.itemCode == 'S-BM1-LH')].availableQty").asArray().containsExactly(3)
            }
        }
    }
}
