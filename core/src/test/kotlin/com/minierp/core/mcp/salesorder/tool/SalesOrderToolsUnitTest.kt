package com.minierp.core.mcp.salesorder.tool

import com.minierp.core.erp.salesorder.domain.OrderLineStatus
import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskDto
import com.minierp.core.erp.salesorder.dto.internal.DeliveryRiskLineDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderDetailDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderHeadDto
import com.minierp.core.erp.salesorder.dto.internal.SalesOrderLineDto
import com.minierp.core.erp.salesorder.exception.SalesOrderErrorCode.SALES_ORDER_NOT_FOUND
import com.minierp.core.erp.salesorder.service.SalesOrderService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mcp.support.ToolCallException
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 수주 도구가 ERP 의 결과를 에이전트에게 줄 모양으로 바꾸는지를 서비스 없이 확인한다.
 * MCP 로 정말 불리는지는 SalesOrderToolsTest 가 본다.
 */
class SalesOrderToolsUnitTest {

    private val salesOrderService = mockk<SalesOrderService>()
    private val salesOrderTools = SalesOrderTools(salesOrderService)

    @Nested
    @DisplayName("getSalesOrder - 수주번호로 수주 한 건을 본다")
    inner class GetSalesOrder {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `수주가 있으면 머리와 줄을 도구의 답으로 옮기고 고객의 내부 번호는 넣지 않는다`() {
                // given
                every { salesOrderService.getDetail("SO-1") } returns SalesOrderDetailDto(
                    head = SalesOrderHeadDto("SO-1", 7, "B사", "B-1", LocalDateTime.of(2026, 12, 3, 6, 54)),
                    lines = listOf(
                        SalesOrderLineDto(1, "F-WA1-RH", "휠아치 몰딩 V1 RH", 50, LocalDate.of(2026, 12, 5), OrderLineStatus.PLANNED),
                    ),
                )

                // when
                val found = salesOrderTools.getSalesOrder("SO-1")

                // then
                assertThat(found.orderNo).isEqualTo("SO-1")
                assertThat(found.customerName).isEqualTo("B사")
                assertThat(found.customerPoNo).isEqualTo("B-1")
                assertThat(found.orderedAt).isEqualTo(LocalDateTime.of(2026, 12, 3, 6, 54))
                assertThat(found.lines).singleElement().satisfies({
                    assertThat(it.lineNo).isEqualTo(1)
                    assertThat(it.itemCode).isEqualTo("F-WA1-RH")
                    assertThat(it.itemName).isEqualTo("휠아치 몰딩 V1 RH")
                    assertThat(it.orderQty).isEqualTo(50)
                    assertThat(it.dueDate).isEqualTo(LocalDate.of(2026, 12, 5))
                    assertThat(it.status).isEqualTo(OrderLineStatus.PLANNED)
                })
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `수주가 없으면 오류 코드와 그 수주번호를 담은 도구의 오류로 알린다`() {
                // given
                every { salesOrderService.getDetail("SO-NOPE") } throws BusinessException(SALES_ORDER_NOT_FOUND, listOf("SO-NOPE"))

                // when & then
                assertThatThrownBy { salesOrderTools.getSalesOrder("SO-NOPE") }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessageContaining("SALES_ORDER_NOT_FOUND")
                    .hasMessageContaining("수주를 찾을 수 없습니다")
                    .hasMessageContaining("SO-NOPE")
            }
        }
    }

    @Nested
    @DisplayName("getDeliveryRisk - 납기가 가까운 줄 중 위험한 것을 본다")
    inner class GetDeliveryRisk {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `며칠을 주지 않으면 기본 일곱 날로 서비스를 부르고 결과를 도구의 답으로 옮긴다`() {
                // given
                every { salesOrderService.getDeliveryRisk(7) } returns DeliveryRiskDto(
                    withinDays = 7,
                    baseDate = LocalDate.of(2026, 11, 23),
                    dueLimit = LocalDate.of(2026, 11, 29),
                    totalLineCount = 3,
                    riskyLineCount = 1,
                    lines = listOf(
                        DeliveryRiskLineDto(
                            "SO-A", 1, "F-LH", "사이드 몰딩 LH", LocalDate.of(2026, 11, 25),
                            100, 60, 40, 1, 40,
                        ),
                    ),
                )

                // when
                val risk = salesOrderTools.getDeliveryRisk(null)

                // then: DLR-02, DLR-03
                assertThat(risk.withinDays).isEqualTo(7)
                assertThat(risk.totalLineCount).isEqualTo(3)
                assertThat(risk.riskyLineCount).isEqualTo(1)
                assertThat(risk.lines).singleElement().satisfies({
                    assertThat(it.orderNo).isEqualTo("SO-A")
                    assertThat(it.shortageQty).isEqualTo(40)
                    assertThat(it.remainingWorkOrderCount).isEqualTo(1)
                    assertThat(it.remainingPlannedQty).isEqualTo(40)
                })
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `며칠이 범위를 벗어나면 오류 코드와 받은 값을 담은 도구의 오류로 알린다`() {
                // given
                every { salesOrderService.getDeliveryRisk(32) } throws BusinessException(
                    INVALID_REQUEST,
                    listOf("withinDays 는 1부터 31 사이여야 합니다: 32"),
                )

                // when & then: DLR-08
                assertThatThrownBy { salesOrderTools.getDeliveryRisk(32) }
                    .isInstanceOf(ToolCallException::class.java)
                    .hasMessageContaining("INVALID_REQUEST")
                    .hasMessageContaining("withinDays 는 1부터 31 사이여야 합니다: 32")
            }
        }
    }
}
