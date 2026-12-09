package com.minierp.core.erp.salesorder.controller

import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.gameclock.support.GameClock
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.mapper.SalesOrderMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.test.web.servlet.assertj.MvcTestResult
import org.springframework.test.web.servlet.assertj.MvcTestResultAssert
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 수주 API를 입구에서 끝까지 실제 Oracle에서 확인한다. API를 부르고, 돌아온 응답과 DB에 남은 것을 본다.
 * 묶음은 API마다, 그 안은 성공과 실패로 나눈다.
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SalesOrderControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var gameClock: GameClock

    var customerId: Long = 0

    @BeforeEach
    fun `고객 하나와 품목 셋을 넣는다`() {
        customerId = masterFixture.고객("A사")
        masterFixture.완제품("F-LH", "사이드 몰딩 LH")
        masterFixture.완제품("F-RH", "사이드 몰딩 RH")
        masterFixture.반제품("S-LH")
        masterFixture.원자재("R-RESIN")
    }

    @Nested
    @DisplayName("POST /api/erp/sales-orders - 수주를 등록한다")
    inner class Register {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `수주를 등록하면 수주번호를 매겨 돌려주고 다시 읽으면 같은 내용이다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when
                val registered = post(
                    """
                    {
                      "customerId": $customerId,
                      "customerPoNo": "PO-100",
                      "lines": [
                        {"itemCode": "F-LH", "orderQty": 2000, "dueDate": "2026-11-27"},
                        {"itemCode": "F-RH", "orderQty": 1500, "dueDate": "2026-11-30"}
                      ]
                    }
                    """,
                )

                // then: 수주번호는 주문한 날짜와 순번으로 만든다
                assertThat(registered).hasStatus(HttpStatus.CREATED)
                val orderNo = registered.string("$.orderNo")
                assertThat(orderNo).matches("SO-20261123-\\d{6}")

                // then: 다시 읽은 내용이 넣은 것과 같다
                val found = mvc.get().uri("/api/erp/sales-orders/{orderNo}", orderNo).exchange()
                assertThat(found).hasStatusOk()
                assertThat(found).bodyJson().isLenientlyEqualTo(
                    """
                    {
                      "orderNo": "$orderNo",
                      "customerId": $customerId,
                      "customerName": "A사",
                      "customerPoNo": "PO-100",
                      "lines": [
                        {"lineNo": 1, "itemCode": "F-LH", "itemName": "사이드 몰딩 LH", "orderQty": 2000, "dueDate": "2026-11-27", "status": "OPEN"},
                        {"lineNo": 2, "itemCode": "F-RH", "itemName": "사이드 몰딩 RH", "orderQty": 1500, "dueDate": "2026-11-30", "status": "OPEN"}
                      ]
                    }
                    """,
                )
            }

            @Test
            fun `주문한 시각을 보내지 않으면 core의 시계로 채운다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when
                val registered = post(order(customerPoNo = null))

                // then: 테스트의 시계는 2026-11-23 09:00 에 멈춰 있다
                assertThat(registered).hasStatus(HttpStatus.CREATED)
                assertThat(registered.string("$.orderedAt")).startsWith("2026-11-23T09:00")
            }

            @Test
            fun `주문한 시각을 보내면 과거의 날짜라도 그 시각으로 저장한다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when: 시뮬레이터가 가상 시계로 3월의 주문을 넣는 경우
                val registered = post(
                    """
                    {
                      "customerId": $customerId,
                      "orderedAt": "2026-03-09T08:30:00",
                      "lines": [{"itemCode": "F-LH", "orderQty": 2000, "dueDate": "2026-03-13"}]
                    }
                    """,
                )

                // then
                assertThat(registered).hasStatus(HttpStatus.CREATED)
                assertThat(registered.string("$.orderedAt")).startsWith("2026-03-09T08:30")
                assertThat(registered.string("$.orderNo")).startsWith("SO-20260309-")
            }

            @Test
            fun `같은 고객의 같은 발주번호가 같은 내용으로 다시 오면 저장하지 않고 이미 있는 수주를 돌려준다`() {
                // given
                val first = post(order(customerPoNo = "PO-100"))

                // when: 응답을 받지 못한 고객이 같은 주문을 다시 보낸다. 주문한 시각은 보내지 않았다
                val second = post(order(customerPoNo = "PO-100"))

                // then: 새로 만든 것이 아니므로 200 이고, 수주번호가 같고, 수주는 한 건이다
                assertThat(first).hasStatus(HttpStatus.CREATED)
                assertThat(second).hasStatus(HttpStatus.OK)
                assertThat(second.string("$.orderNo")).isEqualTo(first.string("$.orderNo"))
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(1)
            }

            @Test
            fun `같은 발주번호가 줄의 순서만 바뀌어 다시 오면 같은 주문으로 본다`() {
                // given
                fun body(first: String, second: String) =
                    """
                    {
                      "customerId": $customerId,
                      "customerPoNo": "PO-100",
                      "lines": [
                        {"itemCode": "$first", "orderQty": 2000, "dueDate": "2026-11-27"},
                        {"itemCode": "$second", "orderQty": 2000, "dueDate": "2026-11-27"}
                      ]
                    }
                    """
                val first = post(body("F-LH", "F-RH"))

                // when: 내용은 같고 줄의 순서만 바뀌었다
                val second = post(body("F-RH", "F-LH"))

                // then: 이미 있는 수주를 돌려주고, 저장된 줄의 순서는 처음 그대로다
                assertThat(second).hasStatus(HttpStatus.OK)
                assertThat(second.string("$.orderNo")).isEqualTo(first.string("$.orderNo"))
                assertThat(second).bodyJson().extractingPath("$.lines[*].itemCode").asArray().containsExactly("F-LH", "F-RH")
            }

            @Test
            fun `발주번호 없이 같은 내용이 다시 오면 따로 저장한다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when: 전화로 받은 주문처럼 고객 발주번호가 없다. 다시 온 것인지 알아볼 수 없다
                val first = post(order(customerPoNo = null))
                val second = post(order(customerPoNo = "  "))

                // then: 빈 글자도 발주번호가 없는 것으로 본다
                assertThat(first).hasStatus(HttpStatus.CREATED)
                assertThat(second).hasStatus(HttpStatus.CREATED)
                assertThat(second.string("$.orderNo")).isNotEqualTo(first.string("$.orderNo"))
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(2)
            }

            @Test
            fun `고객이 다르면 같은 발주번호라도 따로 저장한다`() {
                // given: 고객마다 자기 방식으로 번호를 매긴다
                val otherCustomerId = masterFixture.고객("B사")

                // when
                val first = post(order(customerPoNo = "PO-100"))
                val second = post(order(customerId = otherCustomerId, customerPoNo = "PO-100"))

                // then
                assertThat(first).hasStatus(HttpStatus.CREATED)
                assertThat(second).hasStatus(HttpStatus.CREATED)
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(2)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `계획이나 출하의 확인을 기다리는 동안 주문하면 409 로 받지 않는다 (CNF-03-1)`() {
                // given: 05:00 계획 카드가 떠 있다
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, LocalDateTime.of(2026, 11, 23, 5, 0))

                // when
                val rejected = post(order())

                // then
                assertThat(rejected).hasStatus(HttpStatus.CONFLICT)
                assertThat(rejected.string("$.code")).isEqualTo("GAME_CLOCK_CONFIRMATION_WAITING")
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }

            @Test
            fun `경계의 일이 도는 동안 주문하면 카드가 뜨기 전이라도 409 로 받지 않는다 (CNF-03-3)`() {
                // given: 경비원이 05:00 에 시계를 멈추고 기록을 기다리고 있다. 시계는 컨텍스트가 함께 쓰므로 끝나면 푼다
                gameClock.beginBoundary()
                try {
                    // when
                    val rejected = post(order())

                    // then: 받으면 그 계획에 들어갈지가 때에 따라 갈려 카드와 어긋난다
                    assertThat(rejected).hasStatus(HttpStatus.CONFLICT)
                    assertThat(rejected.string("$.code")).isEqualTo("GAME_CLOCK_BOUNDARY_RUNNING")
                    assertThat(salesOrderMapper.countSalesOrders()).isZero()
                } finally {
                    gameClock.endBoundary()
                }
            }

            @Test
            fun `없는 고객으로 주문하면 받지 않는다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when
                val rejected = post(order(customerId = 999_999))

                // then
                assertThat(rejected).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                assertThat(rejected.string("$.code")).isEqualTo("SALES_ORDER_CUSTOMER_NOT_FOUND")
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }

            @Test
            fun `줄 하나라도 받을 수 없으면 수주 전체를 받지 않고 어느 줄이 왜 틀렸는지 알려 준다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when: 1번은 정상, 2번은 원자재, 3번은 반제품, 4번은 없는 품목, 5번은 납기가 주문한 날보다 앞
                val rejected = post(
                    """
                    {
                      "customerId": $customerId,
                      "lines": [
                        {"itemCode": "F-LH", "orderQty": 2000, "dueDate": "2026-11-27"},
                        {"itemCode": "R-RESIN", "orderQty": 500, "dueDate": "2026-11-27"},
                        {"itemCode": "S-LH", "orderQty": 100, "dueDate": "2026-11-27"},
                        {"itemCode": "NOPE", "orderQty": 100, "dueDate": "2026-11-27"},
                        {"itemCode": "F-RH", "orderQty": 100, "dueDate": "2026-11-22"}
                      ]
                    }
                    """,
                )

                // then
                assertThat(rejected).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                assertThat(rejected.string("$.code")).isEqualTo("SALES_ORDER_INVALID_LINES")
                assertThat(rejected).bodyJson().extractingPath("$.details").asArray().containsExactly(
                    "2번 줄: 원자재는 주문할 수 없습니다 (R-RESIN)",
                    "3번 줄: 반제품은 주문할 수 없습니다 (S-LH)",
                    "4번 줄: 없는 품목입니다 (NOPE)",
                    "5번 줄: 납기가 주문한 날보다 앞입니다 (2026-11-22)",
                )

                // then: 정상인 1번 줄도, 머리도 남지 않는다
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }

            @Test
            fun `수량이 0이거나 줄이 없으면 받지 않는다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when
                val zeroQty = post(order(orderQty = 0))
                val noLines = post("""{"customerId": $customerId, "lines": []}""")
                val noCustomer = post("""{"lines": [{"itemCode": "F-LH", "orderQty": 1, "dueDate": "2026-11-27"}]}""")

                // then: 어느 칸이 왜 틀렸는지가 응답에 나온다
                assertThat(zeroQty).isInvalidRequest()
                assertThat(zeroQty).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("lines[0].orderQty: 수량은 0보다 커야 합니다")
                assertThat(noLines).isInvalidRequest()
                assertThat(noLines).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("lines: 줄이 하나 이상 있어야 합니다")
                assertThat(noCustomer).isInvalidRequest()
                assertThat(noCustomer).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("customerId: 고객은 꼭 있어야 합니다")
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }

            @Test
            fun `빈 줄이 있거나 수량이 칸의 크기를 넘거나 줄이 너무 많으면 받지 않는다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when
                val nullLine = post("""{"customerId": $customerId, "lines": [null]}""")
                val hugeQty = post(order(orderQty = 1_000_000_000_000))
                val tooManyLines = post(
                    """{"customerId": $customerId, "lines": [${(1..201).joinToString(",") { """{"itemCode": "F-LH", "orderQty": 1, "dueDate": "2026-11-27"}""" }}]}""",
                )

                // then: Oracle 의 오류가 그대로 나가지 않고 어느 칸이 왜 틀렸는지가 나온다
                assertThat(nullLine).isInvalidRequest()
                assertThat(nullLine).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("lines[0]: 빈 줄이 있습니다")
                assertThat(hugeQty).isInvalidRequest()
                assertThat(hugeQty).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("lines[0].orderQty: 수량은 999999999999까지입니다")
                assertThat(tooManyLines).isInvalidRequest()
                assertThat(tooManyLines).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("lines: 줄은 200개까지입니다")
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }

            @Test
            fun `요청을 읽을 수 없으면 받지 않는다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when: 날짜의 모양이 틀렸다
                val rejected = post(
                    """{"customerId": $customerId, "lines": [{"itemCode": "F-LH", "orderQty": 1, "dueDate": "11월 27일"}]}""",
                )

                // then
                assertThat(rejected).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(rejected.string("$.code")).isEqualTo("UNREADABLE_REQUEST")
            }

            @Test
            fun `같은 고객의 같은 발주번호가 다른 내용으로 오면 거절하고 이미 있는 수주는 그대로다`() {
                // given
                val first = post(order(customerPoNo = "PO-100", orderQty = 2000))

                // when: 수량이 다르다. 다시 보낸 것이 아니라 실수이거나 수정하려는 것이다
                val second = post(order(customerPoNo = "PO-100", orderQty = 3000))

                // then
                assertThat(second).hasStatus(HttpStatus.CONFLICT)
                assertThat(second.string("$.code")).isEqualTo("SALES_ORDER_DUPLICATE_CUSTOMER_PO_NO")
                assertThat(second).bodyJson().extractingPath("$.details").asArray()
                    .containsExactly("이미 있는 수주: ${first.string("$.orderNo")}")

                val existing = mvc.get().uri("/api/erp/sales-orders/{orderNo}", first.string("$.orderNo")).exchange()
                assertThat(existing).bodyJson().extractingPath("$.lines[0].orderQty").isEqualTo(2000)
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(1)
            }
        }
    }

    @Nested
    @DisplayName("GET /api/erp/sales-orders/{orderNo} - 수주 한 건을 읽는다")
    inner class Get {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `수주번호로 찾으면 머리와 줄을 돌려준다`() {
                // given
                val orderNo = post(order(customerPoNo = "PO-100")).string("$.orderNo")

                // when
                val found = mvc.get().uri("/api/erp/sales-orders/{orderNo}", orderNo).exchange()

                // then
                assertThat(found).hasStatusOk()
                assertThat(found).bodyJson().isLenientlyEqualTo(
                    """
                    {
                      "orderNo": "$orderNo",
                      "customerName": "A사",
                      "customerPoNo": "PO-100",
                      "lines": [{"lineNo": 1, "itemCode": "F-LH", "orderQty": 2000, "dueDate": "2026-11-27", "status": "OPEN"}]
                    }
                    """,
                )
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 수주번호로 찾으면 없다고 알려 준다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when
                val notFound = mvc.get().uri("/api/erp/sales-orders/{orderNo}", "SO-19990101-000001").exchange()

                // then
                assertThat(notFound).hasStatus(HttpStatus.NOT_FOUND)
                assertThat(notFound.string("$.code")).isEqualTo("SALES_ORDER_NOT_FOUND")
            }
        }
    }

    @Nested
    @DisplayName("GET /api/erp/sales-orders - 수주의 목록을 읽는다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `목록을 읽으면 최근에 주문한 것부터 쪽을 나눠 돌려준다`() {
                // given: 주문한 시각이 다른 수주 셋
                val march = post(order(customerPoNo = "PO-1", orderedAt = "2026-03-09T08:00:00", dueDate = "2026-03-13"))
                val june = post(order(customerPoNo = "PO-2", orderedAt = "2026-06-01T08:00:00", dueDate = "2026-06-05"))
                val now = post(order(customerPoNo = "PO-3"))

                // when
                val firstPage = mvc.get().uri("/api/erp/sales-orders?page=0&size=2").exchange()
                val secondPage = mvc.get().uri("/api/erp/sales-orders?page=1&size=2").exchange()

                // then
                assertThat(firstPage).hasStatusOk()
                assertThat(firstPage).bodyJson().extractingPath("$.items[*].orderNo").asArray()
                    .containsExactly(now.string("$.orderNo"), june.string("$.orderNo"))
                assertThat(firstPage).bodyJson().extractingPath("$.total").isEqualTo(3)
                assertThat(firstPage).bodyJson().extractingPath("$.items[0].lineCount").isEqualTo(1)
                assertThat(secondPage).bodyJson().extractingPath("$.items[*].orderNo").asArray()
                    .containsExactly(march.string("$.orderNo"))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `쪽의 크기가 범위를 벗어나면 받지 않는다`() {
                // given: 고객 하나와 품목 셋은 @BeforeEach 에서 넣는다

                // when & then
                val tooBig = mvc.get().uri("/api/erp/sales-orders?size=101").exchange()
                assertThat(tooBig).isInvalidRequest()
                assertThat(tooBig).bodyJson().extractingPath("$.details").asArray().containsExactly("size: 100 이하여야 합니다")

                val tooSmall = mvc.get().uri("/api/erp/sales-orders?size=0").exchange()
                assertThat(tooSmall).isInvalidRequest()
                assertThat(tooSmall)
                    .bodyJson().extractingPath("$.details").asArray().containsExactly("size: 1 이상이어야 합니다")
                val negativePage = mvc.get().uri("/api/erp/sales-orders?page=-1").exchange()
                assertThat(negativePage).isInvalidRequest()
                assertThat(negativePage)
                    .bodyJson().extractingPath("$.details").asArray().containsExactly("page: 0 이상이어야 합니다")

                // 숫자가 아닌 값도 같은 모양의 오류로 돌려준다
                val notNumber = mvc.get().uri("/api/erp/sales-orders?page=abc").exchange()
                assertThat(notNumber).isInvalidRequest()
                assertThat(notNumber).bodyJson().extractingPath("$.details").asArray().containsExactly("page: 값의 모양이 올바르지 않습니다")
            }
        }
    }

    /** 줄 하나짜리 주문의 본문. 테스트마다 바꾸고 싶은 값만 준다. */
    private fun order(
        customerId: Long = this.customerId,
        customerPoNo: String? = null,
        orderedAt: String? = null,
        orderQty: Long = 2000,
        dueDate: String = "2026-11-27",
    ) =
        """
        {
          "customerId": $customerId,
          "customerPoNo": ${customerPoNo?.let { "\"$it\"" }},
          "orderedAt": ${orderedAt?.let { "\"$it\"" }},
          "lines": [{"itemCode": "F-LH", "orderQty": $orderQty, "dueDate": "$dueDate"}]
        }
        """

    private fun post(body: String): MvcTestResult =
        mvc.post().uri("/api/erp/sales-orders").contentType(MediaType.APPLICATION_JSON).content(body).exchange()

    /** 모양이 틀린 요청은 400 과 INVALID_REQUEST 로 거절한다. 실패의 경우마다 상태와 오류 코드를 함께 본다. */
    private fun MvcTestResultAssert.isInvalidRequest() {
        hasStatus(HttpStatus.BAD_REQUEST)
        bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
    }

    private fun MvcTestResult.string(path: String): String =
        com.jayway.jsonpath.JsonPath.read<Any>(response.contentAsString, path).toString()
}
