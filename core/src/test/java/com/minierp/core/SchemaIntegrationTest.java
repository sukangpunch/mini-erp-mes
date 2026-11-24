package com.minierp.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Flyway가 빈 Oracle에 만든 스키마가 규칙(core/.claude/rules/migration.md)대로인지 확인한다.
 * 매퍼가 아직 없는 테이블도 보려고 JDBC를 직접 쓴다. 넣은 줄은 테스트마다 되돌린다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SchemaIntegrationTest {

	private static final Set<String> TABLES = Set.of("ITEM", "BOM", "LINE", "EQUIPMENT", "MOLD", "MOLD_EQUIPMENT",
			"SHIFT", "WORK_CALENDAR", "CUSTOMER", "SUPPLIER", "DEFECT_TYPE", "ITEM_REPLENISHMENT", "SALES_ORDER",
			"SALES_ORDER_LINE", "STOCK_RESERVATION", "PRODUCTION_ORDER", "WORK_ORDER", "EQUIPMENT_STATUS_LOG", "CYCLE_LOG",
			"EQUIPMENT_TELEMETRY_1M", "DEFECT_RECORD", "PRODUCTION_RESULT", "PURCHASE_ORDER", "MATERIAL_LOT",
			"MATERIAL_CHARGE", "STOCK_BALANCE", "STOCK_MOVEMENT", "SHIPMENT");

	@Autowired
	DataSource dataSource;

	Connection connection;

	@BeforeEach
	void 연결을_연다() throws SQLException {
		connection = dataSource.getConnection();
		connection.setAutoCommit(false);
	}

	@AfterEach
	void 넣은_줄을_되돌린다() throws SQLException {
		connection.rollback();
		connection.close();
	}

	@Nested
	@DisplayName("만들어진 것")
	class 만들어진_것 {

		@Test
		void ERD의_테이블이_모두_만들어진다() throws SQLException {
			// when
			List<String> tables = strings("SELECT table_name FROM user_tables WHERE table_name <> 'flyway_schema_history'");

			// then
			assertThat(tables).containsExactlyInAnyOrderElementsOf(TABLES);
		}

		@Test
		void 이름_없는_제약이_없다() throws SQLException {
			// when: NOT NULL 은 이름을 붙이지 않으므로 뺀다
			List<String> unnamed = strings("""
					SELECT table_name || '.' || constraint_name
					FROM user_constraints
					WHERE generated = 'GENERATED NAME'
					  AND table_name <> 'flyway_schema_history'
					  AND NOT (constraint_type = 'C' AND search_condition_vc LIKE '%IS NOT NULL')
					""");

			// then
			assertThat(unnamed).isEmpty();
		}

		@Test
		void 모든_외래_키에_인덱스가_있다() throws SQLException {
			// given: 외래 키마다의 칸, 인덱스마다의 칸(순서대로)
			Map<String, List<String>> foreignKeys = columnsByName("""
					SELECT c.table_name || '.' || c.constraint_name, cc.column_name
					FROM user_constraints c
					JOIN user_cons_columns cc ON cc.constraint_name = c.constraint_name
					WHERE c.constraint_type = 'R'
					  -- cycle_log 는 넣는 일이 가장 많아 기본 키의 인덱스 하나로 시작한다. 나머지는 재 보고 추가한다
					  AND c.table_name <> 'CYCLE_LOG'
					ORDER BY c.constraint_name, cc.position
					""");
			Map<String, List<String>> indexes = columnsByName("""
					SELECT table_name || '.' || index_name, column_name
					FROM user_ind_columns
					ORDER BY index_name, column_position
					""");

			// when: 외래 키의 칸들이 어떤 인덱스의 앞부분을 이루지 않는 것을 찾는다
			List<String> notIndexed = new ArrayList<>();
			foreignKeys.forEach((foreignKey, columns) -> {
				String table = foreignKey.substring(0, foreignKey.indexOf('.'));
				boolean covered = indexes.entrySet()
					.stream()
					.filter(index -> index.getKey().startsWith(table + "."))
					.map(Map.Entry::getValue)
					.anyMatch(indexColumns -> indexColumns.size() >= columns.size()
							&& new HashSet<>(indexColumns.subList(0, columns.size())).equals(new HashSet<>(columns)));
				if (!covered) {
					notIndexed.add(foreignKey);
				}
			});

			// then
			assertThat(foreignKeys).isNotEmpty();
			assertThat(notIndexed).isEmpty();
		}

	}

	@Nested
	@DisplayName("제약이 막는 것")
	class 제약이_막는_것 {

		@Test
		void 정해진_보기에_없는_종류는_거부한다() {
			// when & then
			assertThatThrownBy(() -> execute(
					"INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'X-1', '이름', 'UNKNOWN', 'EA')"))
				.isInstanceOf(SQLException.class)
				.hasMessageContaining("ORA-02290")
				.hasMessageContaining("CK_ITEM_ITEM_TYPE");
		}

		@Test
		void 같은_품목_코드는_두_번_들어가지_않는다() throws SQLException {
			// given
			execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'X-1', '이름', 'RAW', 'KG')");

			// when & then
			assertThatThrownBy(() -> execute(
					"INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (2, 'X-1', '다른 이름', 'RAW', 'KG')"))
				.isInstanceOf(SQLException.class)
				.hasMessageContaining("ORA-00001")
				.hasMessageContaining("UK_ITEM_ITEM_CODE");
		}

		@Test
		void 없는_라인을_가리키는_설비는_거부한다() {
			// when & then
			assertThatThrownBy(() -> execute(
					"INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 999, 'eq01', '1호기')"))
				.isInstanceOf(SQLException.class)
				.hasMessageContaining("ORA-02291")
				.hasMessageContaining("FK_EQUIPMENT_LINE");
		}

		@Test
		void 근무_달력은_자정이_아닌_시각을_거부한다() {
			// when & then
			assertThatThrownBy(() -> execute(
					"INSERT INTO work_calendar (work_date, is_working_day) VALUES (TO_DATE('2026-11-24 09:00', 'YYYY-MM-DD HH24:MI'), TRUE)"))
				.isInstanceOf(SQLException.class)
				.hasMessageContaining("CK_WORK_CALENDAR_WORK_DATE");
		}

		@Test
		void 계측값_요약은_1분의_시작_시각만_받는다() throws SQLException {
			// given
			execute("INSERT INTO line (line_id, line_name, line_type) VALUES (1, '사출 1라인', 'INJECTION')");
			execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 1, 'eq01', '1호기')");
			String summary = """
					INSERT INTO equipment_telemetry_1m (equipment_id, bucket_at, sample_count)
					VALUES (1, TIMESTAMP '%s', 30)
					""";

			// when & then
			execute(summary.formatted("2026-11-24 06:00:00"));
			assertThatThrownBy(() -> execute(summary.formatted("2026-11-24 06:00:02.137"))).isInstanceOf(SQLException.class)
				.hasMessageContaining("ORA-02290")
				.hasMessageContaining("CK_EQUIPMENT_TELEMETRY_1M_BUCKET_AT");
		}

		@Test
		void 올릴_수_없는_금형과_설비의_조합은_작업지시에_적히지_않는다() throws SQLException {
			// given: 금형 1은 설비 1에만 올릴 수 있고, 설비 2에는 올릴 수 없다
			생산오더까지_만든다();
			String workOrder = """
					INSERT INTO work_order (work_order_id, work_order_no, production_order_id, equipment_id, mold_id, work_date,
					                        seq_no, planned_qty, planned_start_at, planned_end_at, status)
					VALUES (%d, 'WO-%d', 1, %d, 1, DATE '2026-11-24', 1, 104,
					        TIMESTAMP '2026-11-24 06:00:00', TIMESTAMP '2026-11-24 07:00:00', 'RELEASED')
					""";

			// when & then: 설비 1은 들어가고 설비 2는 거부된다
			execute(workOrder.formatted(1, 1, 1));
			assertThatThrownBy(() -> execute(workOrder.formatted(2, 2, 2))).isInstanceOf(SQLException.class)
				.hasMessageContaining("ORA-02291")
				.hasMessageContaining("FK_WORK_ORDER_MOLD_EQUIPMENT");
		}

		@Test
		void 재고_이동은_종류와_부호와_원인이_맞아야_한다() throws SQLException {
			// given
			execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'R-1', '수지', 'RAW', 'KG')");
			execute("INSERT INTO supplier (supplier_id, supplier_name) VALUES (1, '공급사')");
			execute("""
					INSERT INTO purchase_order (purchase_order_id, item_id, supplier_id, order_qty, ordered_at, expected_at, status)
					VALUES (1, 1, 1, 500, SYSTIMESTAMP, SYSTIMESTAMP, 'ORDERED')
					""");
			String movement = """
					INSERT INTO stock_movement (movement_id, item_id, movement_type, qty, occurred_at, purchase_order_id)
					VALUES (%d, 1, '%s', %s, SYSTIMESTAMP, %s)
					""";

			// when & then: 입고는 +이고 발주를 가리켜야 한다
			execute(movement.formatted(1, "RECEIPT", "500", "1"));
			assertThatThrownBy(() -> execute(movement.formatted(2, "RECEIPT", "-500", "1")))
				.hasMessageContaining("CK_STOCK_MOVEMENT_QTY");
			assertThatThrownBy(() -> execute(movement.formatted(3, "RECEIPT", "500", "NULL")))
				.hasMessageContaining("CK_STOCK_MOVEMENT_CAUSE");
		}

	}

	@Nested
	@DisplayName("사이클 로그")
	class 사이클_로그 {

		@Test
		void 하루마다_파티션이_생기고_같은_사이클은_날짜가_달라도_거부한다() throws SQLException {
			// given
			작업지시_하나를_만든다();
			String cycle = """
					INSERT INTO cycle_log (equipment_id, cycle_seq, work_order_id, occurred_at, cycle_time_sec)
					VALUES (1, %d, 1, TIMESTAMP '%s', 30.5)
					""";

			// when
			execute(cycle.formatted(1, "2026-11-24 06:00:30"));
			execute(cycle.formatted(2, "2026-11-24 06:01:00"));
			execute(cycle.formatted(3, "2026-11-25 06:00:30"));

			// then: 넣은 이틀의 파티션이 생긴다. 파티션은 되돌려지지 않아 다른 테스트의 것이 섞일 수 있으므로 전체 수를 세지 않는다
			assertThat(strings("""
					SELECT partition_name FROM user_tab_partitions
					WHERE table_name = 'CYCLE_LOG' AND interval = 'YES'
					""")).hasSizeGreaterThanOrEqualTo(2);
			assertThat(strings("""
					SELECT TO_CHAR(TRUNC(occurred_at), 'YYYY-MM-DD') || ':' || COUNT(DISTINCT dbms_rowid.rowid_object(ROWID))
					FROM cycle_log GROUP BY TRUNC(occurred_at) ORDER BY 1
					""")).containsExactly("2026-11-24:1", "2026-11-25:1");
			assertThat(strings("SELECT COUNT(DISTINCT dbms_rowid.rowid_object(ROWID)) FROM cycle_log")).containsExactly("2");
			assertThat(strings("SELECT index_name || ':' || partitioned FROM user_indexes WHERE table_name = 'CYCLE_LOG'"))
				.containsExactly("PK_CYCLE_LOG:NO");
			assertThatThrownBy(() -> execute(cycle.formatted(1, "2026-11-26 06:00:30"))).isInstanceOf(SQLException.class)
				.hasMessageContaining("ORA-00001")
				.hasMessageContaining("PK_CYCLE_LOG");
		}

	}

	@Nested
	@DisplayName("타입")
	class 타입 {

		@Test
		void 참과_거짓_칸은_BOOLEAN이고_그대로_읽힌다() throws SQLException {
			// given
			try (PreparedStatement statement = connection
				.prepareStatement("INSERT INTO work_calendar (work_date, is_working_day) VALUES (DATE '2026-11-22', ?)")) {
				statement.setBoolean(1, false);
				statement.executeUpdate();
			}

			// when
			try (Statement statement = connection.createStatement();
					ResultSet result = statement.executeQuery(
							"SELECT is_working_day FROM work_calendar WHERE NOT is_working_day")) {
				// then
				assertThat(result.next()).isTrue();
				assertThat(result.getBoolean(1)).isFalse();
			}
			assertThat(strings("""
					SELECT data_type FROM user_tab_columns
					WHERE column_name IN ('IS_WORKING_DAY', 'IS_STARTUP_SCRAP')
					""")).containsExactly("BOOLEAN", "BOOLEAN");
		}

	}

	private void 생산오더까지_만든다() throws SQLException {
		execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (1, 'S-1', '성형품', 'SEMI', 'EA')");
		execute("INSERT INTO item (item_id, item_code, item_name, item_type, unit) VALUES (2, 'F-1', '완제품', 'FINISHED', 'EA')");
		execute("INSERT INTO line (line_id, line_name, line_type) VALUES (1, '사출 1라인', 'INJECTION')");
		execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (1, 1, 'eq01', '1호기')");
		execute("INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name) VALUES (2, 1, 'eq02', '2호기')");
		execute("""
				INSERT INTO mold (mold_id, mold_code, mold_type, status, item_id, cavity_count, expected_yield)
				VALUES (1, 'M-1', 'INJECTION_MOLD', 'AVAILABLE', 1, 2, 0.97)
				""");
		execute("INSERT INTO mold_equipment (mold_id, equipment_id, std_cycle_time_sec) VALUES (1, 1, 30)");
		execute("INSERT INTO work_calendar (work_date, is_working_day) VALUES (DATE '2026-11-24', TRUE)");
		execute("INSERT INTO customer (customer_id, customer_name) VALUES (1, '고객')");
		execute("INSERT INTO sales_order (sales_order_id, order_no, customer_id, ordered_at) VALUES (1, 'SO-1', 1, SYSTIMESTAMP)");
		execute("""
				INSERT INTO sales_order_line (sales_order_line_id, sales_order_id, line_no, item_id, order_qty, due_date, status)
				VALUES (1, 1, 1, 2, 100, DATE '2026-11-30', 'OPEN')
				""");
		execute("""
				INSERT INTO production_order (production_order_id, production_order_no, sales_order_line_id, item_id,
				                              required_qty, planned_qty, due_date, status)
				VALUES (1, 'PO-1', 1, 1, 100, 104, DATE '2026-11-30', 'PLANNED')
				""");
	}

	private void 작업지시_하나를_만든다() throws SQLException {
		생산오더까지_만든다();
		execute("""
				INSERT INTO work_order (work_order_id, work_order_no, production_order_id, equipment_id, mold_id, work_date,
				                        seq_no, planned_qty, planned_start_at, planned_end_at, status)
				VALUES (1, 'WO-1', 1, 1, 1, DATE '2026-11-24', 1, 104,
				        TIMESTAMP '2026-11-24 06:00:00', TIMESTAMP '2026-11-24 07:00:00', 'RUNNING')
				""");
	}

	private void execute(String sql) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.executeUpdate(sql);
		}
	}

	private List<String> strings(String sql) throws SQLException {
		List<String> values = new ArrayList<>();
		try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
			while (result.next()) {
				values.add(result.getString(1));
			}
		}
		return values;
	}

	private Map<String, List<String>> columnsByName(String sql) throws SQLException {
		Map<String, List<String>> columns = new LinkedHashMap<>();
		try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
			while (result.next()) {
				columns.computeIfAbsent(result.getString(1), key -> new ArrayList<>()).add(result.getString(2));
			}
		}
		return columns;
	}

}
