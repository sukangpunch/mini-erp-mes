package com.minierp.core.salesorder

import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.salesorder.mapper.SalesOrderMapper
import com.minierp.core.support.FixedClockConfiguration
import com.minierp.core.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.assertj.MockMvcTester
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 같은 주문이 동시에 두 번 들어오는 경우를 본다.
 * 요청마다 따로 커밋해야 서로를 볼 수 있으므로 롤백으로 감싸지 않고, 끝난 뒤에 넣은 것을 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
class SalesOrderControllerConcurrencyTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.`수주와 기준정보를 지운다`()
    }

    @Nested
    @DisplayName("POST /api/sales-orders - 수주를 등록한다")
    inner class Register {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `같은 발주번호의 같은 주문이 동시에 여러 번 와도 수주는 한 건이고 모두 같은 수주번호를 받는다`() {
                // given
                val customerId = masterFixture.`고객`("A사")
                masterFixture.`완제품`("F-LH")
                val body =
                    """
                    {
                      "customerId": $customerId,
                      "customerPoNo": "PO-100",
                      "lines": [{"itemCode": "F-LH", "orderQty": 2000, "dueDate": "2026-11-27"}]
                    }
                    """
                val start = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(SENDERS)

                // when: 여덟 곳에서 같은 주문을 같은 순간에 보낸다
                val results = (1..SENDERS)
                    .map {
                        pool.submit<Pair<Int, String>> {
                            start.await()
                            val result = mvc.post().uri("/api/sales-orders").contentType(MediaType.APPLICATION_JSON).content(body).exchange()
                            result.response.status to result.response.contentAsString
                        }
                    }
                    .also { start.countDown() }
                    .map { it.get(30, TimeUnit.SECONDS) }
                pool.shutdown()

                // then: 하나만 새로 만들어지고(201) 나머지는 이미 있는 것을 돌려받는다(200). 오류는 없다
                assertThat(results.map { it.first }.sorted()).isEqualTo(listOf(200, 200, 200, 200, 200, 200, 200, 201))
                assertThat(results.map { com.jayway.jsonpath.JsonPath.read<String>(it.second, "$.orderNo") }.toSet()).hasSize(1)
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(1)
            }
        }
    }

    companion object {
        private const val SENDERS = 8
    }
}
