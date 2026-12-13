package com.minierp.core.erp.salesorder.mapper

import com.minierp.core.erp.salesorder.fixture.DeliveryRiskSeed
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.domain.SalesOrder
import com.minierp.core.erp.salesorder.domain.SalesOrderLine
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderHeadDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderLineDto
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DuplicateKeyException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/** 수주 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class SalesOrderMapperTest {

    @Autowired
    lateinit var salesOrderMapper: SalesOrderMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var deliveryRiskSeed: DeliveryRiskSeed

    var customerId: Long = 0
    var lhItemId: Long = 0
    var rhItemId: Long = 0

    @BeforeEach
    fun `고객 하나와 완제품 둘을 넣는다`() {
        // 수를 세고 목록 전체를 견주는 테스트가 있어 빈 테이블에서 시작한다. 커밋하는 테스트가 남긴 줄이 있어도 흔들리지 않는다.
        // 여기서 지운 것도 테스트가 끝나면 되돌아간다
        masterFixture.수주와_기준정보를_지운다()
        customerId = masterFixture.고객("A사")
        lhItemId = masterFixture.완제품("F-LH", "사이드 몰딩 LH")
        rhItemId = masterFixture.완제품("F-RH", "사이드 몰딩 RH")
    }

    @Nested
    @DisplayName("findNextSalesOrderId - 수주의 번호를 시퀀스에서 받는다")
    inner class FindNextSalesOrderId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `부를 때마다 더 큰 번호를 받는다`() {
                // given: 한 트랜잭션에서 사이에 다른 문장 없이 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = salesOrderMapper.findNextSalesOrderId()
                val second = salesOrderMapper.findNextSalesOrderId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("findNextSalesOrderLineIds - 수주 줄의 번호를 필요한 만큼 한 번에 받는다")
    inner class FindNextSalesOrderLineIds {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `셋을 달라고 하면 서로 다른 번호 셋을 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val ids = salesOrderMapper.findNextSalesOrderLineIds(3)

                // then
                assertThat(ids).hasSize(3).doesNotHaveDuplicates()
            }

            @Test
            fun `같은 수를 두 번 달라고 하면 겹치지 않는 번호를 받는다`() {
                // given: 한 트랜잭션에서 같은 인자로 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = salesOrderMapper.findNextSalesOrderLineIds(2)
                val second = salesOrderMapper.findNextSalesOrderLineIds(2)

                // then
                assertThat(first + second).hasSize(4).doesNotHaveDuplicates()
            }

            @Test
            fun `0개를 달라고 해도 하나가 나온다`() {
                // given: CONNECT BY LEVEL 은 조건과 관계없이 첫 줄을 낸다. 그래서 부르는 쪽이 1 이상일 때만 부른다

                // when & then
                assertThat(salesOrderMapper.findNextSalesOrderLineIds(0)).hasSize(1)
            }
        }
    }

    @Nested
    @DisplayName("insertSalesOrder - 수주의 머리를 넣는다")
    inner class InsertSalesOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `머리를 넣고 다시 읽으면 넣은 값과 같다`() {
                // given
                val orderedAt = LocalDateTime.of(2026, 11, 23, 9, 0, 0, 123_000_000)

                // when
                insertHead("SO-1", customerPoNo = "PO-100", orderedAt = orderedAt)

                // then: 시각은 1000분의 1초까지 남는다
                assertThat(salesOrderMapper.findHeadByOrderNo("SO-1"))
                    .isEqualTo(SalesOrderHeadDto("SO-1", customerId, "A사", "PO-100", orderedAt))
            }

            @Test
            fun `발주번호가 없는 머리는 같은 고객이어도 여러 건 들어간다`() {
                // given: 따로 준비할 것이 없다

                // when
                insertHead("SO-1", customerPoNo = null)
                insertHead("SO-2", customerPoNo = null)

                // then
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(2)
                assertThat(salesOrderMapper.findHeadByOrderNo("SO-1")?.customerPoNo).isNull()
            }

            @Test
            fun `고객이 다르면 같은 발주번호라도 들어간다`() {
                // given
                val otherCustomerId = masterFixture.고객("B사")

                // when
                insertHead("SO-1", customerPoNo = "PO-100")
                insertHead("SO-2", customerPoNo = "PO-100", customerId = otherCustomerId)

                // then
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(2)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 고객의 같은 발주번호를 두 번 넣으면 발주번호의 유일 인덱스에 걸린다`() {
                // given
                insertHead("SO-1", customerPoNo = "PO-100")

                // when & then: SalesOrderService 가 이 인덱스의 이름으로 "다시 온 주문"을 알아본다
                assertThatThrownBy { insertHead("SO-2", customerPoNo = "PO-100") }
                    .isInstanceOf(DuplicateKeyException::class.java)
                    .hasMessageContaining("UK_SALES_ORDER_CUSTOMER_PO_NO")
            }

            @Test
            fun `같은 수주번호를 두 번 넣으면 수주번호의 유일 제약에 걸린다`() {
                // given
                insertHead("SO-1")

                // when & then
                assertThatThrownBy { insertHead("SO-1") }
                    .isInstanceOf(DuplicateKeyException::class.java)
                    .hasMessageContaining("UK_SALES_ORDER_ORDER_NO")
            }

            @Test
            fun `없는 고객의 머리는 들어가지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { insertHead("SO-1", customerId = 999_999_999) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("insertSalesOrderLines - 줄 여러 개를 문장 하나로 넣는다")
    inner class InsertSalesOrderLines {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `줄 둘을 넣고 다시 읽으면 넣은 값과 같다`() {
                // given
                val salesOrderId = insertHead("SO-1")

                // when
                salesOrderMapper.insertSalesOrderLines(
                    listOf(
                        line(salesOrderId, lineNo = 1, itemId = lhItemId, orderQty = 2000, dueDate = "2026-11-27"),
                        line(salesOrderId, lineNo = 2, itemId = rhItemId, orderQty = 1500, dueDate = "2026-11-30"),
                    ),
                )

                // then
                assertThat(salesOrderMapper.findLinesByOrderNo("SO-1")).containsExactly(
                    SalesOrderLineDto(1, "F-LH", "사이드 몰딩 LH", 2000, LocalDate.of(2026, 11, 27), OrderLineStatus.OPEN),
                    SalesOrderLineDto(2, "F-RH", "사이드 몰딩 RH", 1500, LocalDate.of(2026, 11, 30), OrderLineStatus.OPEN),
                )
            }

            @Test
            fun `줄 하나만 넣어도 들어간다`() {
                // given: UNION ALL 로 잇는 문장이라 줄이 하나일 때를 따로 본다
                val salesOrderId = insertHead("SO-1")

                // when
                salesOrderMapper.insertSalesOrderLines(listOf(line(salesOrderId, lineNo = 1)))

                // then
                assertThat(salesOrderMapper.findLinesByOrderNo("SO-1")).hasSize(1)
            }

            @Test
            fun `줄 이백 개를 한 번에 넣는다`() {
                // given: 요청이 받는 줄 수의 상한이다
                val salesOrderId = insertHead("SO-1")
                val ids = salesOrderMapper.findNextSalesOrderLineIds(200)

                // when
                salesOrderMapper.insertSalesOrderLines(
                    ids.mapIndexed { index, id -> line(salesOrderId, lineNo = index + 1L, salesOrderLineId = id) },
                )

                // then
                assertThat(salesOrderMapper.findLinesByOrderNo("SO-1")).hasSize(200)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 품목의 줄은 들어가지 않는다`() {
                // given
                val salesOrderId = insertHead("SO-1")

                // when & then
                assertThatThrownBy { salesOrderMapper.insertSalesOrderLines(listOf(line(salesOrderId, lineNo = 1, itemId = 999_999_999))) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
            }

            @Test
            fun `같은 수주에 같은 줄 번호를 두 번 넣으면 걸린다`() {
                // given
                val salesOrderId = insertHead("SO-1")

                // when & then
                assertThatThrownBy {
                    salesOrderMapper.insertSalesOrderLines(listOf(line(salesOrderId, lineNo = 1), line(salesOrderId, lineNo = 1)))
                }.isInstanceOf(DuplicateKeyException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findHeadByOrderNo - 수주번호로 머리를 고객 이름과 함께 읽는다")
    inner class FindHeadByOrderNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `수주가 여럿이어도 그 수주번호의 머리만 그 고객의 이름과 함께 읽는다`() {
                // given
                val otherCustomerId = masterFixture.고객("B사")
                insertHead("SO-1", customerPoNo = "PO-A")
                insertHead("SO-2", customerPoNo = "PO-B", customerId = otherCustomerId)

                // when
                val head = salesOrderMapper.findHeadByOrderNo("SO-2")

                // then
                assertThat(head).isEqualTo(SalesOrderHeadDto("SO-2", otherCustomerId, "B사", "PO-B", ORDERED_AT))
            }

            @Test
            fun `없는 수주번호로 읽으면 null 이다`() {
                // given
                insertHead("SO-1")

                // when & then
                assertThat(salesOrderMapper.findHeadByOrderNo("SO-NOPE")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findLinesByOrderNo - 수주번호로 줄을 품목과 함께 읽는다")
    inner class FindLinesByOrderNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 순서와 관계없이 줄 번호의 순서로 읽는다`() {
                // given: 3, 1, 2 의 순서로 넣는다
                val salesOrderId = insertHead("SO-1")
                salesOrderMapper.insertSalesOrderLines(
                    listOf(line(salesOrderId, lineNo = 3), line(salesOrderId, lineNo = 1), line(salesOrderId, lineNo = 2)),
                )

                // when
                val lines = salesOrderMapper.findLinesByOrderNo("SO-1")

                // then
                assertThat(lines.map { it.lineNo }).containsExactly(1, 2, 3)
            }

            @Test
            fun `다른 수주의 줄은 읽지 않는다`() {
                // given
                val first = insertHead("SO-1")
                val second = insertHead("SO-2")
                salesOrderMapper.insertSalesOrderLines(listOf(line(first, lineNo = 1, itemId = lhItemId)))
                salesOrderMapper.insertSalesOrderLines(listOf(line(second, lineNo = 1, itemId = rhItemId)))

                // when
                val lines = salesOrderMapper.findLinesByOrderNo("SO-2")

                // then
                assertThat(lines.map { it.itemCode }).containsExactly("F-RH")
            }

            @Test
            fun `없는 수주번호로 읽으면 빈 목록이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(salesOrderMapper.findLinesByOrderNo("SO-NOPE")).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("findOrderNoByCustomerPoNo - 같은 고객의 같은 발주번호로 들어온 수주를 찾는다")
    inner class FindOrderNoByCustomerPoNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `같은 고객의 같은 발주번호가 있으면 그 수주번호를 돌려준다`() {
                // given
                insertHead("SO-1", customerPoNo = "PO-100")
                insertHead("SO-2", customerPoNo = "PO-200")

                // when & then
                assertThat(salesOrderMapper.findOrderNoByCustomerPoNo(customerId, "PO-200")).isEqualTo("SO-2")
            }

            @Test
            fun `발주번호가 같아도 고객이 다르면 찾지 않는다`() {
                // given
                val otherCustomerId = masterFixture.고객("B사")
                insertHead("SO-1", customerPoNo = "PO-100")

                // when & then
                assertThat(salesOrderMapper.findOrderNoByCustomerPoNo(otherCustomerId, "PO-100")).isNull()
            }

            @Test
            fun `그 발주번호의 수주가 없으면 null 이다`() {
                // given
                insertHead("SO-1", customerPoNo = "PO-100")

                // when & then
                assertThat(salesOrderMapper.findOrderNoByCustomerPoNo(customerId, "PO-NOPE")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findSummaries - 수주 목록의 한 쪽을 읽는다")
    inner class FindSummaries {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `최근에 주문한 것부터 읽고 줄 수를 센다`() {
                // given: 3월, 6월, 11월의 수주. 6월의 것에만 줄이 둘 있다
                insertHead("SO-MAR", orderedAt = LocalDateTime.of(2026, 3, 9, 8, 0))
                val june = insertHead("SO-JUN", orderedAt = LocalDateTime.of(2026, 6, 1, 8, 0))
                insertHead("SO-NOV", orderedAt = LocalDateTime.of(2026, 11, 23, 9, 0))
                salesOrderMapper.insertSalesOrderLines(listOf(line(june, lineNo = 1), line(june, lineNo = 2)))

                // when
                val summaries = salesOrderMapper.findSummaries(offset = 0, size = 10)

                // then
                assertThat(summaries.map { it.orderNo }).containsExactly("SO-NOV", "SO-JUN", "SO-MAR")
                assertThat(summaries.map { it.lineCount }).containsExactly(0, 2, 0)
                assertThat(summaries.first().customerName).isEqualTo("A사")
            }

            @Test
            fun `건너뛸 수와 크기만큼만 읽는다`() {
                // given: 1월부터 5월까지 다섯 건
                (1..5).forEach { month -> insertHead("SO-$month", orderedAt = LocalDateTime.of(2026, month, 1, 8, 0)) }

                // when: 최근 것 둘을 건너뛰고 둘을 읽는다
                val summaries = salesOrderMapper.findSummaries(offset = 2, size = 2)

                // then
                assertThat(summaries.map { it.orderNo }).containsExactly("SO-3", "SO-2")
            }

            @Test
            fun `주문한 시각이 같으면 나중에 넣은 것이 먼저 나와 쪽 사이에서 순서가 흔들리지 않는다`() {
                // given: 같은 시각의 수주 셋
                insertHead("SO-A")
                insertHead("SO-B")
                insertHead("SO-C")

                // when: 한 줄씩 세 쪽으로 읽는다
                val pages = (0L..2L).map { salesOrderMapper.findSummaries(offset = it, size = 1).single().orderNo }

                // then: 겹치거나 빠지는 것이 없다
                assertThat(pages).containsExactly("SO-C", "SO-B", "SO-A")
            }

            @Test
            fun `끝을 넘어 읽으면 빈 목록이다`() {
                // given
                insertHead("SO-1")

                // when & then
                assertThat(salesOrderMapper.findSummaries(offset = 10, size = 10)).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("countSalesOrders - 수주의 수를 센다")
    inner class CountSalesOrders {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `줄 수와 관계없이 수주의 수를 센다`() {
                // given: 수주 둘, 그중 하나에 줄이 둘
                val first = insertHead("SO-1")
                insertHead("SO-2")
                salesOrderMapper.insertSalesOrderLines(listOf(line(first, lineNo = 1), line(first, lineNo = 2)))

                // when & then
                assertThat(salesOrderMapper.countSalesOrders()).isEqualTo(2)
            }

            @Test
            fun `수주가 없으면 0 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(salesOrderMapper.countSalesOrders()).isZero()
            }
        }
    }

    /** 머리 하나를 넣고 그 번호를 돌려준다. */
    @Nested
    @DisplayName("findOpenLinesDueBy - 계획할 수주 줄을 계획하는 순서로 읽는다")
    inner class FindOpenLinesDueBy {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `납기가 기준일까지인 OPEN 줄만 돌려준다`() {
                // given: 기준일은 12-07 이다. 그날이 납기인 줄, 하루 뒤인 줄, 이미 계획한 줄, 납기가 지난 줄
                val salesOrderId = insertHead("SO-20261123-000001")
                salesOrderMapper.insertSalesOrderLines(
                    listOf(
                        line(salesOrderId, 1, dueDate = "2026-12-07"),
                        line(salesOrderId, 2, dueDate = "2026-12-08"),
                        line(salesOrderId, 3, dueDate = "2026-11-27").copy(status = OrderLineStatus.PLANNED),
                        line(salesOrderId, 4, dueDate = "2026-11-20"),
                    ),
                )

                // when
                val lines = salesOrderMapper.findOpenLinesDueBy(LocalDate.of(2026, 12, 7))

                // then: 기준일 당일은 들어가고, 납기가 이미 지난 줄도 들어간다
                assertThat(lines).extracting("lineNo").containsExactly(4L, 1L)
            }

            @Test
            fun `줄마다 계획에 필요한 것을 돌려준다`() {
                // given
                val salesOrderId = insertHead("SO-20261123-000001")
                val line = line(salesOrderId, 1, orderQty = 100)
                salesOrderMapper.insertSalesOrderLines(listOf(line))

                // when
                val found = salesOrderMapper.findOpenLinesDueBy(LocalDate.of(2026, 12, 7)).single()

                // then
                assertThat(found.salesOrderLineId).isEqualTo(line.salesOrderLineId)
                assertThat(found.orderNo).isEqualTo("SO-20261123-000001")
                assertThat(found.lineNo).isEqualTo(1)
                assertThat(found.itemId).isEqualTo(lhItemId)
                assertThat(found.itemCode).isEqualTo("F-LH")
                assertThat(found.orderQty).isEqualTo(100)
                assertThat(found.dueDate).isEqualTo(LocalDate.of(2026, 11, 27))
            }

            @Test
            fun `납기, 주문한 시각, 수주번호, 줄 번호의 순서로 돌려준다`() {
                // given: 넣는 순서를 일부러 섞는다
                val late = insertHead("SO-20261123-000003", orderedAt = ORDERED_AT.plusDays(1))
                val early = insertHead("SO-20261123-000002", orderedAt = ORDERED_AT)
                val sameTime = insertHead("SO-20261123-000001", orderedAt = ORDERED_AT)
                salesOrderMapper.insertSalesOrderLines(
                    listOf(
                        line(late, 1, dueDate = "2026-11-27"),
                        line(late, 2, dueDate = "2026-11-25"),
                        line(early, 2, dueDate = "2026-11-27"),
                        line(early, 1, dueDate = "2026-11-27"),
                        line(sameTime, 1, dueDate = "2026-11-27"),
                    ),
                )

                // when
                val lines = salesOrderMapper.findOpenLinesDueBy(LocalDate.of(2026, 12, 7))

                // then: 납기가 가장 이른 것, 그다음은 먼저 주문한 것, 주문한 시각이 같으면 수주번호와 줄 번호
                assertThat(lines).extracting("orderNo", "lineNo").containsExactly(
                    tuple("SO-20261123-000003", 2L),
                    tuple("SO-20261123-000001", 1L),
                    tuple("SO-20261123-000002", 1L),
                    tuple("SO-20261123-000002", 2L),
                    tuple("SO-20261123-000003", 1L),
                )
            }

            @Test
            fun `해당하는 줄이 없으면 빈 목록을 돌려준다`() {
                // given: 수주가 없다

                // when
                val lines = salesOrderMapper.findOpenLinesDueBy(LocalDate.of(2026, 12, 7))

                // then
                assertThat(lines).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("countOpenLinesDueAfter - 납기가 멀어 남겨 둘 수주 줄을 센다")
    inner class CountOpenLinesDueAfter {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `납기가 기준일보다 뒤인 OPEN 줄의 수를 돌려준다`() {
                // given: 기준일 당일, 하루 뒤, 석 달 뒤, 석 달 뒤지만 이미 계획한 줄
                val salesOrderId = insertHead("SO-20261123-000001")
                salesOrderMapper.insertSalesOrderLines(
                    listOf(
                        line(salesOrderId, 1, dueDate = "2026-12-07"),
                        line(salesOrderId, 2, dueDate = "2026-12-08"),
                        line(salesOrderId, 3, dueDate = "2027-02-20"),
                        line(salesOrderId, 4, dueDate = "2027-02-20").copy(status = OrderLineStatus.PLANNED),
                    ),
                )

                // when
                val count = salesOrderMapper.countOpenLinesDueAfter(LocalDate.of(2026, 12, 7))

                // then
                assertThat(count).isEqualTo(2)
            }

            @Test
            fun `해당하는 줄이 없으면 0을 돌려준다`() {
                // given: 수주가 없다

                // when
                val count = salesOrderMapper.countOpenLinesDueAfter(LocalDate.of(2026, 12, 7))

                // then
                assertThat(count).isZero()
            }
        }
    }

    @Nested
    @DisplayName("findPlannedLinesDueBy - 보낼 수주 줄을 보내는 순서로 읽는다")
    inner class FindPlannedLinesDueBy {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `납기가 기준일까지인 계획된 줄만 납기가 이른 것부터 돌려준다`() {
                // given: 기준일은 12-04 다. 그날이 납기인 줄, 하루 뒤인 줄, 아직 계획하지 않은 줄, 이미 보낸 줄, 납기가 지난 줄
                val salesOrderId = insertHead("SO-20261123-000001")
                salesOrderMapper.insertSalesOrderLines(
                    listOf(
                        line(salesOrderId, 1, dueDate = "2026-12-04").copy(status = OrderLineStatus.PLANNED),
                        line(salesOrderId, 2, dueDate = "2026-12-05").copy(status = OrderLineStatus.PLANNED),
                        line(salesOrderId, 3, dueDate = "2026-12-04"),
                        line(salesOrderId, 4, dueDate = "2026-12-04").copy(status = OrderLineStatus.SHIPPED),
                        line(salesOrderId, 5, dueDate = "2026-12-01").copy(status = OrderLineStatus.PLANNED),
                    ),
                )

                // when
                val lines = salesOrderMapper.findPlannedLinesDueBy(LocalDate.of(2026, 12, 4))

                // then: 납기가 지난 줄도 들어간다(SHIP-02-2)
                assertThat(lines).extracting("orderNo", "lineNo").containsExactly(tuple("SO-20261123-000001", 5L), tuple("SO-20261123-000001", 1L))
            }
        }
    }

    @Nested
    @DisplayName("findLineByIdForUpdate - 수주 줄 하나를 잠그고 읽는다")
    inner class FindLineByIdForUpdate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 줄을 돌려준다`() {
                // given
                val salesOrderId = insertHead("SO-20261123-000001")
                val line = line(salesOrderId, 1).copy(status = OrderLineStatus.PLANNED)
                salesOrderMapper.insertSalesOrderLines(listOf(line))

                // when & then
                assertThat(salesOrderMapper.findLineByIdForUpdate(line.salesOrderLineId)).isEqualTo(line)
            }

            @Test
            fun `없는 줄이면 null 이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(salesOrderMapper.findLineByIdForUpdate(999_999_999)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("updateLineStatus - 수주 줄의 상태를 바꾼다")
    inner class UpdateLineStatus {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `지금의 상태가 맞으면 바꾸고 고친 줄 수 1을 돌려준다`() {
                // given
                val salesOrderId = insertHead("SO-20261123-000001")
                val line = line(salesOrderId, 1)
                salesOrderMapper.insertSalesOrderLines(listOf(line))

                // when
                val updated = salesOrderMapper.updateLineStatus(line.salesOrderLineId, OrderLineStatus.OPEN, OrderLineStatus.PLANNED)

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(salesOrderMapper.findLinesByOrderNo("SO-20261123-000001").single().status)
                    .isEqualTo(OrderLineStatus.PLANNED)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `지금의 상태가 다르면 바꾸지 않고 0을 돌려준다`() {
                // given: 이미 계획한 줄
                val salesOrderId = insertHead("SO-20261123-000001")
                val line = line(salesOrderId, 1).copy(status = OrderLineStatus.PLANNED)
                salesOrderMapper.insertSalesOrderLines(listOf(line))

                // when: OPEN 인 줄을 PLANNED 로 바꾸려 한다
                val updated = salesOrderMapper.updateLineStatus(line.salesOrderLineId, OrderLineStatus.OPEN, OrderLineStatus.PLANNED)

                // then
                assertThat(updated).isZero()
            }

            @Test
            fun `없는 줄이면 0을 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val updated = salesOrderMapper.updateLineStatus(999_999_999, OrderLineStatus.OPEN, OrderLineStatus.PLANNED)

                // then
                assertThat(updated).isZero()
            }
        }
    }

    @Nested
    @DisplayName("findDeliveryRiskLines - 납기 위험을 판단할 줄을 예약과 남은 작업지시와 함께 읽는다")
    inner class FindDeliveryRiskLines {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `기준일까지의 OPEN 과 PLANNED 줄을 납기 순서로 읽고 지난 납기도 포함한다`() {
                // given: 시나리오 공장. 오늘은 2026-11-23이고 기준일은 7일째인 11-29다
                masterFixture.계획과_기준정보를_지운다()
                deliveryRiskSeed.시나리오_공장()

                // when
                val lines = salesOrderMapper.findDeliveryRiskLines(LocalDate.of(2026, 11, 29))

                // then: DLR-02, DLR-05, DLR-06. D는 기간 밖이고 E는 출하되어 없다
                assertThat(lines.map { it.orderNo }).containsExactly("SO-DR-C", "SO-DR-B", "SO-DR-A")
                assertThat(lines.map { it.shortageQty }).containsExactly(20L, 0L, 40L)
                val a = lines.single { it.orderNo == "SO-DR-A" }
                assertThat(a.itemCode).isEqualTo("F-DR")
                assertThat(a.orderQty).isEqualTo(100)
                assertThat(a.reservedQty).isEqualTo(60)
                assertThat(a.remainingWorkOrderCount).isEqualTo(1)
                assertThat(a.remainingPlannedQty).isEqualTo(40)
                val c = lines.single { it.orderNo == "SO-DR-C" }
                assertThat(c.remainingWorkOrderCount).isZero()
                assertThat(c.remainingPlannedQty).isZero()
            }

            @Test
            fun `남은 작업지시는 RELEASED 와 RUNNING 만 세고 마감과 취소는 세지 않는다`() {
                // given: A에 상태가 다른 작업지시를 더한다
                masterFixture.계획과_기준정보를_지운다()
                deliveryRiskSeed.시나리오_공장()
                deliveryRiskSeed.상태별_작업지시를_더한다()

                // when
                val lines = salesOrderMapper.findDeliveryRiskLines(LocalDate.of(2026, 11, 29))

                // then: DLR-07. RELEASED 40과 RUNNING 10만 남는다
                val a = lines.single { it.orderNo == "SO-DR-A" }
                assertThat(a.remainingWorkOrderCount).isEqualTo(2)
                assertThat(a.remainingPlannedQty).isEqualTo(50)
            }

            @Test
            fun `납기가 같으면 수주번호 순서로 읽는다`() {
                // given: B와 납기가 같고 수주번호가 앞서는 줄을 나중에 넣는다
                masterFixture.계획과_기준정보를_지운다()
                deliveryRiskSeed.시나리오_공장()
                deliveryRiskSeed.같은_납기_줄을_더한다()

                // when
                val lines = salesOrderMapper.findDeliveryRiskLines(LocalDate.of(2026, 11, 29))

                // then: DLR-06
                assertThat(lines.map { it.orderNo }).containsExactly("SO-DR-C", "SO-DR-AA", "SO-DR-B", "SO-DR-A")
            }

            @Test
            fun `기준일을 늘리면 먼 납기의 줄도 읽는다`() {
                // given: 시나리오 공장. 기준일은 31일째인 12-23이다
                masterFixture.계획과_기준정보를_지운다()
                deliveryRiskSeed.시나리오_공장()

                // when
                val lines = salesOrderMapper.findDeliveryRiskLines(LocalDate.of(2026, 12, 23))

                // then: DLR-02
                assertThat(lines.map { it.orderNo }).containsExactly("SO-DR-C", "SO-DR-B", "SO-DR-A", "SO-DR-D")
                assertThat(lines.single { it.orderNo == "SO-DR-D" }.shortageQty).isEqualTo(100)
            }
        }
    }

    private fun insertHead(
        orderNo: String,
        customerPoNo: String? = null,
        customerId: Long = this.customerId,
        orderedAt: LocalDateTime = ORDERED_AT,
    ): Long {
        val salesOrderId = salesOrderMapper.findNextSalesOrderId()
        salesOrderMapper.insertSalesOrder(SalesOrder(salesOrderId, orderNo, customerId, customerPoNo, orderedAt))
        return salesOrderId
    }

    private fun line(
        salesOrderId: Long,
        lineNo: Long,
        itemId: Long = lhItemId,
        orderQty: Long = 2000,
        dueDate: String = "2026-11-27",
        salesOrderLineId: Long = salesOrderMapper.findNextSalesOrderLineIds(1).single(),
    ) = SalesOrderLine(salesOrderLineId, salesOrderId, lineNo, itemId, orderQty, LocalDate.parse(dueDate), OrderLineStatus.OPEN)

    companion object {
        private val ORDERED_AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
    }
}
