package com.minierp.core.flow.mapper

import com.minierp.core.erp.stock.fixture.StockFixture
import com.minierp.core.flow.fixture.ResetFixtureMapper
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.gameclock.domain.ClockChangeType
import com.minierp.core.gameclock.domain.JobType
import com.minierp.core.gameclock.fixture.GameClockFixture
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.calllog.domain.McpCallLog
import com.minierp.core.mcp.calllog.mapper.McpCallLogMapper
import com.minierp.core.mcp.fixture.McpCallerFixture
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.core.io.ClassPathResource
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 초기화의 SQL 이 거래와 시계의 테이블을 비우고 기준정보를 남기는지 실제 Oracle 에서 확인한다(RST-02).
 * 테스트의 트랜잭션 안에서 지우므로 끝나면 되돌아가 다른 테스트의 줄을 지우지 않는다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class ResetMapperTest {

    @Autowired
    lateinit var resetMapper: ResetMapper

    @Autowired
    lateinit var resetFixtureMapper: ResetFixtureMapper

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var stockFixture: StockFixture

    @Autowired
    lateinit var gameClockFixture: GameClockFixture

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @Autowired
    lateinit var mcpCallLogMapper: McpCallLogMapper

    @Nested
    @DisplayName("deleteTransactionTables - 거래와 시계의 테이블을 비운다")
    inner class DeleteTransactionTables {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쌓인 수주와 작업지시와 사이클과 재고와 시계를 모두 비우고 기준정보는 남긴다`() {
                // given: RST-01-1. 수주, 생산오더, 작업지시 둘, 사이클, 불량, 재고, 시계, 확인을 기다리는 계획이 쌓여 있다
                val (first, _) = workOrderSeed.사출_작업지시_둘()
                productionFixture.사이클(first, count = 3, from = LocalDateTime.of(2026, 11, 24, 6, 0))
                masterFixture.불량_유형("SILVER_STREAK")
                productionFixture.불량(first, qty = 1, detectedAt = LocalDateTime.of(2026, 11, 24, 6, 5))
                stockFixture.재고(masterFixture.원자재("R-PP"), onHandQty = 10)
                gameClockFixture.시계(ClockChangeType.PAUSE, LocalDateTime.of(2026, 12, 9, 10, 0), LocalDateTime.of(2026, 12, 3, 14, 20), 60)
                gameClockFixture.확인을_기다리는_일(JobType.PLAN, LocalDateTime.of(2026, 12, 3, 5, 0))
                val caller = mcpCallerFixture.부르는_사람을_넣는다()
                mcpCallLogMapper.insertMcpCallLog(
                    McpCallLog(mcpCallLogMapper.findNextMcpCallLogId(), "get_stock", caller.userId, LocalDateTime.of(2026, 12, 3, 9, 0), "{}", "OK", null),
                )
                // 변경안은 작업지시를, 호출 기록은 변경안을 가리킨다. 가리키는 쪽부터 지워야 한다
                resetFixtureMapper.insertRejectedChangeRequest(first.workOrderId, caller.userId)

                // when
                resetMapper.deleteTransactionTables()

                // then: 비우는 테이블은 0줄이고, 기준정보와 계획 잠금의 줄과 사용자는 남는다
                assertThat(CLEARED.associateWith { resetFixtureMapper.count(it) }).allSatisfy { _, count -> assertThat(count).isZero() }
                assertThat(listOf("customer", "item", "line", "equipment", "mold", "mold_equipment", "work_calendar", "app_user"))
                    .allSatisfy { assertThat(resetFixtureMapper.count(it)).isPositive() }
                assertThat(resetFixtureMapper.count("planning_lock")).isEqualTo(1)
            }

            @Test
            fun `스키마의 테이블은 모두 비우는 것과 남기는 것 가운데 하나다`() {
                // given: 새 테이블을 만들고 어느 쪽인지 정하지 않으면 초기화한 뒤에도 지난 시험의 줄이 남는다
                val deleted = DELETE_FROM.findAll(ClassPathResource(MAPPER_XML).getContentAsString(Charsets.UTF_8))
                    .map { it.groupValues[1].lowercase() }
                    .toList()

                // when
                val tables = resetFixtureMapper.findTableNames()

                // then
                assertThat(deleted).containsExactlyInAnyOrderElementsOf(CLEARED)
                assertThat(tables).containsExactlyInAnyOrderElementsOf(CLEARED + KEPT)
            }
        }
    }

    companion object {
        private const val MAPPER_XML = "mapper/flow/ResetMapper.xml"
        private val DELETE_FROM = Regex("DELETE FROM (\\w+)", RegexOption.IGNORE_CASE)

        // 기준정보 12개(시드 파일이 넣는 것), 계획 잠금의 줄(스키마 파일이 넣는다), 로그인하는 사용자, Flyway 의 기록,
        // 문서 검색의 문서와 조각(게임 시계와 상관없는 고정 자료) (RST-02)
        private val KEPT = listOf(
            "item", "bom", "line", "equipment", "mold", "mold_equipment", "shift", "work_calendar",
            "customer", "supplier", "defect_type", "item_replenishment",
            "planning_lock", "app_user", "flyway_schema_history", "document", "document_chunk",
        )

        private val CLEARED = listOf(
            "stock_movement", "stock_reservation", "shipment", "material_charge", "material_lot", "purchase_order",
            "stock_balance", "defect_record", "production_result", "cycle_log", "equipment_status_log",
            "equipment_telemetry_1m", "work_order", "production_order", "sales_order_line", "sales_order",
            "scheduled_job_run", "game_clock_change", "mcp_call_log", "change_request",
        )
    }
}
