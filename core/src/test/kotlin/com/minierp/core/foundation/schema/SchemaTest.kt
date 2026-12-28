package com.minierp.core.foundation.schema

import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.sql.Connection
import java.sql.SQLException
import javax.sql.DataSource

/**
 * Flyway가 빈 Oracle에 만든 스키마가 규칙(core/.claude/rules/migration.md)대로인지 확인한다.
 * 매퍼가 아직 없는 테이블도 보려고 JDBC를 직접 쓴다. 넣은 줄은 테스트마다 되돌린다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class SchemaTest {

    @Autowired
    lateinit var dataSource: DataSource

    lateinit var connection: Connection

    @BeforeEach
    fun `연결을 연다`() {
        connection = dataSource.connection
        connection.autoCommit = false
    }

    @AfterEach
    fun `넣은 줄을 되돌린다`() {
        connection.rollback()
        connection.close()
    }

    @Nested
    @DisplayName("만들어진 것")
    inner class Created {

        @Test
        fun `ERD의 테이블이 모두 만들어진다`() {
            // given: 따로 준비할 것이 없다

            // when
            val tables = strings("SELECT table_name FROM user_tables WHERE table_name <> 'flyway_schema_history'")

            // then
            assertThat(tables).containsExactlyInAnyOrderElementsOf(TABLES)
        }

        @Test
        fun `이름 없는 제약이 없다`() {
            // given: 따로 준비할 것이 없다

            // when: NOT NULL 은 이름을 붙이지 않으므로 뺀다
            val unnamed = strings(
                """
                SELECT table_name || '.' || constraint_name
                FROM user_constraints
                WHERE generated = 'GENERATED NAME'
                  AND table_name <> 'flyway_schema_history'
                  AND NOT (constraint_type = 'C' AND search_condition_vc LIKE '%IS NOT NULL')
                """,
            )

            // then
            assertThat(unnamed).isEmpty()
        }

        @Test
        fun `모든 외래 키에 인덱스가 있다`() {
            // given: 외래 키마다의 칸, 인덱스마다의 칸(순서대로)
            val foreignKeys = columnsByName(
                """
                SELECT c.table_name || '.' || c.constraint_name, cc.column_name
                FROM user_constraints c
                JOIN user_cons_columns cc ON cc.constraint_name = c.constraint_name
                WHERE c.constraint_type = 'R'
                  -- cycle_log 는 넣는 일이 가장 많아 기본 키의 인덱스 하나로 시작한다. 나머지는 재 보고 추가한다
                  AND c.table_name <> 'CYCLE_LOG'
                ORDER BY c.constraint_name, cc.position
                """,
            )
            val indexes = columnsByName(
                """
                SELECT table_name || '.' || index_name, column_name
                FROM user_ind_columns
                ORDER BY index_name, column_position
                """,
            )

            // when: 외래 키의 칸들이 어떤 인덱스의 앞부분을 이루지 않는 것을 찾는다
            val notIndexed = foreignKeys.filter { (foreignKey, columns) ->
                val table = foreignKey.substringBefore('.')
                indexes
                    .filterKeys { it.startsWith("$table.") }
                    .values
                    .none { it.size >= columns.size && it.take(columns.size).toSet() == columns.toSet() }
            }.keys

            // then
            assertThat(foreignKeys).isNotEmpty()
            assertThat(notIndexed).isEmpty()
        }
    }

    @Nested
    @DisplayName("제약이 막는 것")
    inner class Rejected {

        @Test
        fun `정해진 보기에 없는 종류는 거부한다`() {
            // given: 따로 준비할 것이 없다

            // when & then
            assertThatThrownBy {
                execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'X-1', '이름', 'UNKNOWN', 'EA')")
            }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-02290")
                .hasMessageContaining("CK_ITEM_ITEM_TYPE")
        }

        @Test
        fun `같은 품목 코드는 두 번 들어가지 않는다`() {
            // given
            execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'X-1', '이름', 'RAW', 'KG')")

            // when & then
            assertThatThrownBy {
                execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (2, 'X-1', '다른 이름', 'RAW', 'KG')")
            }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-00001")
                .hasMessageContaining("UK_ITEM_ITEM_CODE")
        }

        @Test
        fun `없는 라인을 가리키는 설비는 거부한다`() {
            // given: 따로 준비할 것이 없다

            // when & then
            assertThatThrownBy {
                execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 999, 'eq01', '1호기')")
            }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-02291")
                .hasMessageContaining("FK_EQUIPMENT_LINE")
        }

        @Test
        fun `근무 달력은 자정이 아닌 시각을 거부한다`() {
            // given: 따로 준비할 것이 없다

            // when & then
            assertThatThrownBy {
                execute(
                    """
                    INSERT INTO work_calendar (work_date, is_working_day)
                    VALUES (TO_DATE('2026-11-24 09:00', 'YYYY-MM-DD HH24:MI'), TRUE)
                    """,
                )
            }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("CK_WORK_CALENDAR_WORK_DATE")
        }

        @Test
        fun `계측값 요약은 1분의 시작 시각만 받는다`() {
            // given
            execute("INSERT INTO line (line_id, line_name, line_type) VALUES (1, '사출 1라인', 'INJECTION')")
            execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 1, 'eq01', '1호기')")
            fun summary(bucketAt: String) =
                "INSERT INTO equipment_telemetry_1m (equipment_id, bucket_at, sample_count) VALUES (1, TIMESTAMP '$bucketAt', 30)"

            // when & then
            execute(summary("2026-11-24 06:00:00"))
            assertThatThrownBy { execute(summary("2026-11-24 06:00:02.137")) }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-02290")
                .hasMessageContaining("CK_EQUIPMENT_TELEMETRY_1M_BUCKET_AT")
        }

        @Test
        fun `올릴 수 없는 금형과 설비의 조합은 작업지시에 적히지 않는다`() {
            // given: 금형 1은 설비 1에만 올릴 수 있고, 설비 2에는 올릴 수 없다
            `생산오더까지 만든다`()

            // when & then: 설비 1은 들어가고 설비 2는 거부된다
            execute(workOrder(workOrderId = 1, equipmentId = 1, status = "RELEASED"))
            assertThatThrownBy { execute(workOrder(workOrderId = 2, equipmentId = 2, status = "RELEASED")) }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-02291")
                .hasMessageContaining("FK_WORK_ORDER_MOLD_EQUIPMENT")
        }

        @Test
        fun `같은 고객의 같은 발주번호는 한 번만 들어가고 발주번호가 없는 주문은 여러 건 들어간다`() {
            // given
            execute("INSERT INTO customer (customer_id, customer_name) VALUES (1, 'A사')")
            execute("INSERT INTO customer (customer_id, customer_name) VALUES (2, 'B사')")
            fun order(id: Int, customerId: Int, customerPoNo: String?) =
                """
                INSERT INTO sales_order (sales_order_id, order_no, customer_id, customer_po_no, ordered_at)
                VALUES ($id, 'SO-$id', $customerId, ${customerPoNo?.let { "'$it'" } ?: "NULL"}, TIMESTAMP '2026-11-24 09:00:00')
                """

            // when & then: 발주번호가 없는 주문(전화 주문)은 같은 고객이 여러 번 할 수 있다
            execute(order(1, 1, null))
            execute(order(2, 1, null))

            // 고객이 다르면 같은 발주번호를 쓸 수 있다. 고객마다 번호를 따로 매긴다
            execute(order(3, 1, "PO-100"))
            execute(order(4, 2, "PO-100"))

            // 같은 고객이 다른 발주번호로 주문하는 것은 된다
            execute(order(5, 1, "PO-101"))

            // 같은 고객의 같은 발주번호는 거부한다
            assertThatThrownBy { execute(order(6, 1, "PO-100")) }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-00001")
                .hasMessageContaining("UK_SALES_ORDER_CUSTOMER_PO_NO")

            // 거부된 뒤에도 발주번호 없는 주문은 계속 들어간다
            execute(order(7, 1, null))
        }

        @Test
        fun `재고 이동은 종류와 부호와 원인이 맞아야 한다`() {
            // given
            execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'R-1', '수지', 'RAW', 'KG')")
            execute("INSERT INTO supplier (supplier_id, supplier_name) VALUES (1, '공급사')")
            execute(
                """
                INSERT INTO purchase_order (purchase_order_id, item_id, supplier_id, order_qty, ordered_at, expected_at, status)
                VALUES (1, 1, 1, 500, SYSTIMESTAMP, SYSTIMESTAMP, 'ORDERED')
                """,
            )
            fun receipt(movementId: Int, qty: String, purchaseOrderId: String) =
                """
                INSERT INTO stock_movement (movement_id, item_id, movement_type, qty, occurred_at, purchase_order_id)
                VALUES ($movementId, 1, 'RECEIPT', $qty, SYSTIMESTAMP, $purchaseOrderId)
                """

            // when & then: 입고는 +이고 발주를 가리켜야 한다
            execute(receipt(1, "500", "1"))
            assertThatThrownBy { execute(receipt(2, "-500", "1")) }
                .hasMessageContaining("CK_STOCK_MOVEMENT_QTY")
            assertThatThrownBy { execute(receipt(3, "500", "NULL")) }
                .hasMessageContaining("CK_STOCK_MOVEMENT_CAUSE")
        }

        @Test
        fun `정정은 작업지시를 가리켜야 하고 늘리든 줄이든 0 이 아니어야 한다`() {
            // given: 마감한 뒤에 늦게 온 기록으로 고치는 작업지시
            `생산오더까지 만든다`()
            execute(workOrder(workOrderId = 1, equipmentId = 1, status = "CLOSED"))
            fun adjustment(movementId: Int, qty: String, workOrderId: String) =
                """
                INSERT INTO stock_movement (movement_id, item_id, movement_type, qty, occurred_at, work_order_id)
                VALUES ($movementId, 1, 'ADJUSTMENT', $qty, SYSTIMESTAMP, $workOrderId)
                """

            // when & then
            execute(adjustment(1, "-3", "1"))
            execute(adjustment(2, "2", "1"))
            assertThatThrownBy { execute(adjustment(3, "0", "1")) }
                .hasMessageContaining("CK_STOCK_MOVEMENT_QTY")
            assertThatThrownBy { execute(adjustment(4, "-3", "NULL")) }
                .hasMessageContaining("CK_STOCK_MOVEMENT_CAUSE")
        }
    }

    @Nested
    @DisplayName("변경안")
    inner class ChangeRequest {

        @Test
        fun `상태와 승인 기록과 실행 시각과 실패 까닭이 서로 맞아야 한다`() {
            // given: 작업지시 하나와 사용자 하나
            `작업지시와 사용자까지 만든다`()

            // when & then: 맞는 모양은 들어간다
            execute(changeRequest(1, "REJECTED", decided = true))
            execute(changeRequest(2, "EXECUTED", decided = true, executed = true))
            execute(changeRequest(3, "FAILED", decided = true, executed = true, failureReason = "'시작한 작업지시'"))
            // 등록됨인데 승인한 사람이 있으면 거부한다
            assertThatThrownBy { execute(changeRequest(4, "PROPOSED", decided = true)) }
                .hasMessageContaining("CK_CHANGE_REQUEST_DECIDED")
            // 승인됨인데 승인한 사람이 없으면 거부한다
            assertThatThrownBy { execute(changeRequest(5, "APPROVED")) }
                .hasMessageContaining("CK_CHANGE_REQUEST_DECIDED")
            // 실행하지 않았는데 실행 시각이 있으면 거부한다
            assertThatThrownBy { execute(changeRequest(6, "APPROVED", decided = true, executed = true)) }
                .hasMessageContaining("CK_CHANGE_REQUEST_EXECUTED_AT")
            // 실행 실패인데 까닭이 없으면 거부한다
            assertThatThrownBy { execute(changeRequest(7, "FAILED", decided = true, executed = true)) }
                .hasMessageContaining("CK_CHANGE_REQUEST_FAILURE_REASON")
            // 모르는 상태는 거부한다
            assertThatThrownBy { execute(changeRequest(8, "DONE", decided = true)) }
                .hasMessageContaining("CK_CHANGE_REQUEST_STATUS")
            // 미리보기는 JSON 이어야 한다
            assertThatThrownBy { execute(changeRequest(9, "REJECTED", decided = true, previewJson = "'not json'")) }
                .hasMessageContaining("CK_CHANGE_REQUEST_PREVIEW_JSON")
        }

        @Test
        fun `등록됨이나 승인됨인 변경안은 하나만 들어가고 끝난 변경안은 여럿 들어간다`() {
            // given: APV-09. 기다리는 변경안이 하나 있다
            `작업지시와 사용자까지 만든다`()
            execute(changeRequest(1, "PROPOSED"))
            execute(changeRequest(2, "REJECTED", decided = true))
            execute(changeRequest(3, "REJECTED", decided = true))

            // when & then: 등록됨도 승인됨도 더 들어가지 않는다
            assertThatThrownBy { execute(changeRequest(4, "PROPOSED")) }
                .hasMessageContaining("ORA-00001")
                .hasMessageContaining("UK_CHANGE_REQUEST_PENDING")
            assertThatThrownBy { execute(changeRequest(5, "APPROVED", decided = true)) }
                .hasMessageContaining("UK_CHANGE_REQUEST_PENDING")
        }

        private fun `작업지시와 사용자까지 만든다`() {
            `생산오더까지 만든다`()
            execute(workOrder(workOrderId = 1, equipmentId = 1, status = "RELEASED"))
            execute("INSERT INTO app_user (user_id, login_id, password_hash, display_name) VALUES (1, 'admin', '-', '관리자')")
        }

        private fun changeRequest(
            id: Int,
            status: String,
            decided: Boolean = false,
            executed: Boolean = false,
            failureReason: String = "NULL",
            previewJson: String = "'{}'",
        ) =
            """
            INSERT INTO change_request (change_request_id, work_order_id, status, to_equipment_id, to_work_date,
                                        from_equipment_id, from_work_date, from_start_at, from_end_at,
                                        preview_start_at, preview_end_at, preview_json, reason, proposed_by, proposed_at,
                                        decided_by, decided_at, executed_at, failure_reason)
            VALUES ($id, 1, '$status', 1, DATE '2026-11-24', 1, DATE '2026-11-24',
                    TIMESTAMP '2026-11-24 06:00:00', TIMESTAMP '2026-11-24 07:00:00',
                    TIMESTAMP '2026-11-24 08:00:00', TIMESTAMP '2026-11-24 09:00:00', $previewJson, '고장', 1,
                    TIMESTAMP '2026-11-24 05:00:00',
                    ${if (decided) "1" else "NULL"}, ${if (decided) "TIMESTAMP '2026-11-24 05:10:00'" else "NULL"},
                    ${if (executed) "TIMESTAMP '2026-11-24 05:20:00'" else "NULL"}, $failureReason)
            """
    }

    @Nested
    @DisplayName("사이클 로그")
    inner class CycleLog {

        @Test
        fun `하루마다 파티션이 생기고 같은 사이클은 날짜가 달라도 거부한다`() {
            // given
            `생산오더까지 만든다`()
            execute(workOrder(workOrderId = 1, equipmentId = 1, status = "RUNNING"))
            fun cycle(cycleSeq: Int, occurredAt: String) =
                """
                INSERT INTO cycle_log (equipment_id, cycle_seq, work_order_id, occurred_at, cycle_time_sec)
                VALUES (1, $cycleSeq, 1, TIMESTAMP '$occurredAt', 30.5)
                """

            // when
            execute(cycle(1, "2026-11-24 06:00:30"))
            execute(cycle(2, "2026-11-24 06:01:00"))
            execute(cycle(3, "2026-11-25 06:00:30"))

            // then: 넣은 이틀이 서로 다른 파티션에 들어간다.
            // 파티션은 되돌려지지 않아 다른 테스트의 것이 섞일 수 있으므로 전체 수를 세지 않는다
            assertThat(strings("SELECT partition_name FROM user_tab_partitions WHERE table_name = 'CYCLE_LOG' AND interval = 'YES'"))
                .hasSizeGreaterThanOrEqualTo(2)
            assertThat(
                strings(
                    """
                    SELECT TO_CHAR(TRUNC(occurred_at), 'YYYY-MM-DD') || ':' || COUNT(DISTINCT dbms_rowid.rowid_object(ROWID))
                    FROM cycle_log GROUP BY TRUNC(occurred_at) ORDER BY 1
                    """,
                ),
            ).containsExactly("2026-11-24:1", "2026-11-25:1")
            assertThat(strings("SELECT COUNT(DISTINCT dbms_rowid.rowid_object(ROWID)) FROM cycle_log"))
                .containsExactly("2")
            assertThat(strings("SELECT index_name || ':' || partitioned FROM user_indexes WHERE table_name = 'CYCLE_LOG'"))
                .containsExactly("PK_CYCLE_LOG:NO")
            assertThatThrownBy { execute(cycle(1, "2026-11-26 06:00:30")) }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-00001")
                .hasMessageContaining("PK_CYCLE_LOG")
        }
    }

    @Nested
    @DisplayName("문서 검색")
    inner class DocumentSearch {

        @Test
        fun `문서 종류마다 맞는 이름표 하나만 채워야 한다`() {
            // given: 설비 하나, 금형 하나, 불량 유형 하나
            `설비와 금형과 불량 유형까지 만든다`()

            // when & then: 맞는 짝은 들어간다
            execute(document(1, "EQUIPMENT_MANUAL", equipmentId = "1"))
            execute(document(2, "WORK_STANDARD", moldId = "1"))
            execute(document(3, "DEFECT_GUIDE", defectTypeCode = "'SILVER_STREAK'"))
            execute(document(4, "LAW"))
            execute(document(5, "PROCEDURE"))
            // 설비 매뉴얼인데 설비가 없으면 거부한다
            assertThatThrownBy { execute(document(6, "EQUIPMENT_MANUAL")) }
                .hasMessageContaining("CK_DOCUMENT_LABEL")
            // 작업표준서에 설비까지 붙으면 거부한다
            assertThatThrownBy { execute(document(7, "WORK_STANDARD", equipmentId = "1", moldId = "1")) }
                .hasMessageContaining("CK_DOCUMENT_LABEL")
            // 법령에 이름표가 붙으면 거부한다
            assertThatThrownBy { execute(document(8, "LAW", defectTypeCode = "'SILVER_STREAK'")) }
                .hasMessageContaining("CK_DOCUMENT_LABEL")
            // 모르는 종류는 거부한다. 이름표의 짝에도 맞는 갈래가 없어 어느 검사가 먼저 걸릴지는 Oracle 이 정한다
            assertThatThrownBy { execute(document(9, "MEMO")) }
                .hasMessageMatching("(?s).*CK_DOCUMENT_(DOCUMENT_TYPE|LABEL).*")
        }

        @Test
        fun `한 설비와 금형과 불량 유형에 문서는 하나이고 이름표 없는 문서는 여럿 들어간다`() {
            // given: 설비 하나와 금형 하나에 문서가 하나씩 있다
            `설비와 금형과 불량 유형까지 만든다`()
            execute(document(1, "EQUIPMENT_MANUAL", equipmentId = "1"))
            execute(document(2, "WORK_STANDARD", moldId = "1"))

            // when & then: 이름표 없는 법령은 여럿 들어간다
            execute(document(3, "LAW"))
            execute(document(4, "LAW"))
            // 같은 설비의 매뉴얼은 두 번 들어가지 않는다
            assertThatThrownBy { execute(document(5, "EQUIPMENT_MANUAL", equipmentId = "1")) }
                .hasMessageContaining("UK_DOCUMENT_EQUIPMENT_ID")
            // 같은 금형의 작업표준서는 두 번 들어가지 않는다
            assertThatThrownBy { execute(document(6, "WORK_STANDARD", moldId = "1")) }
                .hasMessageContaining("UK_DOCUMENT_MOLD_ID")
        }

        @Test
        fun `조각은 문서 안의 순서가 겹치지 않고 좌표는 숫자 1024개만 받는다`() {
            // given: 법령 하나
            execute(document(1, "LAW"))

            // when & then: 1024개의 좌표는 들어간다
            insertChunk(1, 1, 1024)
            // 같은 문서의 같은 순서는 거부한다
            assertThatThrownBy { insertChunk(2, 1, 1024) }
                .hasMessageContaining("UK_DOCUMENT_CHUNK_DOCUMENT_ID_CHUNK_NO")
            // 숫자 수가 다른 좌표는 거부한다(다른 모델로 만든 좌표)
            assertThatThrownBy { insertChunk(3, 2, 768) }
                .isInstanceOf(SQLException::class.java)
                .hasMessageContaining("ORA-51803")
        }

        private fun `설비와 금형과 불량 유형까지 만든다`() {
            execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'S-1', '성형품', 'SEMI', 'EA')")
            execute("INSERT INTO line (line_id, line_name, line_type) VALUES (1, '사출 1라인', 'INJECTION')")
            execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 1, 'eq01', '1호기')")
            execute(
                """
                INSERT INTO mold (mold_id, mold_code, mold_type, status, item_id, cavity_count, expected_yield)
                VALUES (1, 'M-1', 'INJECTION_MOLD', 'AVAILABLE', 1, 2, 0.97)
                """,
            )
            execute(
                """
                INSERT INTO defect_type (defect_type_code, defect_type_name, is_startup_scrap)
                VALUES ('SILVER_STREAK', '은줄', FALSE)
                """,
            )
        }

        private fun document(
            documentId: Int,
            documentType: String,
            equipmentId: String = "NULL",
            moldId: String = "NULL",
            defectTypeCode: String = "NULL",
        ) =
            """
            INSERT INTO document (document_id, document_code, document_type, title, source_url, effective_date,
                                  equipment_id, mold_id, defect_type_code, content_hash, embedding_model)
            VALUES ($documentId, 'DOC-$documentId', '$documentType', '문서 $documentId', 'https://example.org/$documentId',
                    DATE '2026-12-27', $equipmentId, $moldId, $defectTypeCode, 'hash', 'bge-m3')
            """

        // 좌표의 글은 4000 바이트를 넘어 SQL 에 바로 적지 못하므로 값으로 넘긴다
        private fun insertChunk(chunkId: Int, chunkNo: Int, dimensions: Int) {
            connection.prepareStatement(
                """
                INSERT INTO document_chunk (chunk_id, document_id, chunk_no, section_label, content, embedding)
                VALUES (?, 1, ?, '제1조', '본문', TO_VECTOR(?))
                """,
            ).use { statement ->
                statement.setInt(1, chunkId)
                statement.setInt(2, chunkNo)
                statement.setString(3, List(dimensions) { "0.1" }.joinToString(",", "[", "]"))
                statement.executeUpdate()
            }
        }
    }

    @Nested
    @DisplayName("타입")
    inner class Types {

        @Test
        fun `참과 거짓 칸은 BOOLEAN이고 그대로 읽힌다`() {
            // given
            connection.prepareStatement("INSERT INTO work_calendar (work_date, is_working_day) VALUES (DATE '2026-11-22', ?)")
                .use { statement ->
                    statement.setBoolean(1, false)
                    statement.executeUpdate()
                }

            // when
            val isWorkingDay = connection.createStatement().use { statement ->
                statement.executeQuery("SELECT is_working_day FROM work_calendar WHERE NOT is_working_day").use { result ->
                    assertThat(result.next()).isTrue()
                    result.getBoolean(1)
                }
            }

            // then
            assertThat(isWorkingDay).isFalse()
            assertThat(
                strings(
                    """
                    SELECT data_type FROM user_tab_columns
                    WHERE column_name IN ('IS_WORKING_DAY', 'IS_STARTUP_SCRAP')
                    """,
                ),
            ).containsExactly("BOOLEAN", "BOOLEAN")
        }
    }

    private fun `생산오더까지 만든다`() {
        execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'S-1', '성형품', 'SEMI', 'EA')")
        execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (2, 'F-1', '완제품', 'FINISHED', 'EA')")
        execute("INSERT INTO line (line_id, line_name, line_type) VALUES (1, '사출 1라인', 'INJECTION')")
        execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 1, 'eq01', '1호기')")
        execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (2, 1, 'eq02', '2호기')")
        execute(
            """
            INSERT INTO mold (mold_id, mold_code, mold_type, status, item_id, cavity_count, expected_yield)
            VALUES (1, 'M-1', 'INJECTION_MOLD', 'AVAILABLE', 1, 2, 0.97)
            """,
        )
        execute("INSERT INTO mold_equipment (mold_id, equipment_id, std_cycle_time_sec) VALUES (1, 1, 30)")
        execute("INSERT INTO work_calendar (work_date, is_working_day) VALUES (DATE '2026-11-24', TRUE)")
        execute("INSERT INTO customer (customer_id, customer_name) VALUES (1, '고객')")
        execute("INSERT INTO sales_order (sales_order_id, order_no, customer_id, ordered_at) VALUES (1, 'SO-1', 1, SYSTIMESTAMP)")
        execute(
            """
            INSERT INTO sales_order_line (sales_order_line_id, sales_order_id, line_no, item_id, order_qty, due_date, status)
            VALUES (1, 1, 1, 2, 100, DATE '2026-11-30', 'OPEN')
            """,
        )
        execute(
            """
            INSERT INTO production_order (production_order_id, production_order_no, sales_order_line_id, item_id,
                                          required_qty, planned_qty, due_date, status)
            VALUES (1, 'PO-1', 1, 1, 100, 104, DATE '2026-11-30', 'PLANNED')
            """,
        )
    }

    private fun workOrder(
        workOrderId: Int,
        equipmentId: Int,
        status: String,
    ) =
        """
        INSERT INTO work_order (work_order_id, work_order_no, production_order_id, equipment_id, mold_id, work_date,
                                seq_no, planned_qty, planned_start_at, planned_end_at, status)
        VALUES ($workOrderId, 'WO-$workOrderId', 1, $equipmentId, 1, DATE '2026-11-24', 1, 104,
                TIMESTAMP '2026-11-24 06:00:00', TIMESTAMP '2026-11-24 07:00:00', '$status')
        """

    private fun execute(sql: String) {
        connection.createStatement().use { it.executeUpdate(sql) }
    }

    private fun strings(sql: String): List<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                buildList {
                    while (result.next()) add(result.getString(1))
                }
            }
        }

    private fun columnsByName(sql: String): Map<String, List<String>> =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                buildMap<String, MutableList<String>> {
                    while (result.next()) getOrPut(result.getString(1)) { mutableListOf() }.add(result.getString(2))
                }
            }
        }

    companion object {
        private val TABLES = setOf(
            "ITEM", "BOM", "LINE", "EQUIPMENT", "MOLD", "MOLD_EQUIPMENT", "SHIFT", "WORK_CALENDAR", "CUSTOMER",
            "SUPPLIER", "DEFECT_TYPE", "ITEM_REPLENISHMENT", "SALES_ORDER", "SALES_ORDER_LINE", "STOCK_RESERVATION",
            "PRODUCTION_ORDER", "WORK_ORDER", "PLANNING_LOCK", "EQUIPMENT_STATUS_LOG", "CYCLE_LOG", "EQUIPMENT_TELEMETRY_1M",
            "DEFECT_RECORD", "PRODUCTION_RESULT", "PURCHASE_ORDER", "MATERIAL_LOT", "MATERIAL_CHARGE", "STOCK_BALANCE",
            "STOCK_MOVEMENT", "SHIPMENT", "GAME_CLOCK_CHANGE", "SCHEDULED_JOB_RUN", "APP_USER",
            "MCP_CALL_LOG", "CHANGE_REQUEST", "DOCUMENT", "DOCUMENT_CHUNK",
        )
    }
}
