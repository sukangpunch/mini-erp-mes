package com.minierp.core.foundation.schema

import com.minierp.core.foundation.support.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.core.io.ClassPathResource
import org.yaml.snakeyaml.Yaml
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.time.LocalDate
import javax.sql.DataSource

/**
 * 실제로 띄울 때 넣는 기준정보(db/seed)가 끝까지 들어가고, 시뮬레이터의 기준정보(simulator/data/factory.yaml)와 같은지 본다.
 * 테스트의 DB 에는 기준정보를 넣지 않으므로(config/application.yml) 여기서 직접 넣고 테스트마다 되돌린다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class MasterSeedTest {

    @Autowired
    lateinit var dataSource: DataSource

    lateinit var connection: Connection

    @BeforeEach
    fun `기준정보를 넣는다`() {
        connection = dataSource.connection
        connection.autoCommit = false
        runSeed()
    }

    @AfterEach
    fun `넣은 줄을 되돌린다`() {
        connection.rollback()
        connection.close()
    }

    @Nested
    @DisplayName("넣는 것")
    inner class Loaded {

        @Test
        fun `두 번 넣어도 줄 수가 같다`() {
            // given
            val before = counts()

            // when: 파일이 바뀌면 Flyway 가 다시 돌린다
            runSeed()

            // then
            assertThat(counts()).isEqualTo(before)
        }

        @Test
        fun `다시 넣어도 쉬는 날로 바꾼 날은 그대로다`() {
            // given: 운영 중에 하루를 쉬는 날로 바꿨다
            execute("UPDATE work_calendar SET is_working_day = FALSE WHERE work_date = DATE '2027-01-01'")

            // when: 다른 기준정보를 고쳐 파일이 다시 돈다
            runSeed()

            // then
            assertThat(ordered("SELECT CASE WHEN is_working_day THEN 'Y' ELSE 'N' END FROM work_calendar WHERE work_date = DATE '2027-01-01'"))
                .containsExactly("N")
        }

        @Test
        fun `이름이 같은 라인과 공급사가 생겨도 다시 넣을 수 있다`() {
            // given: 이름에는 유일 제약이 없어 같은 이름의 줄이 생길 수 있다. 다시 돌다 실패하면 core 가 뜨지 못한다
            execute("INSERT INTO line (line_id, line_name, line_type) VALUES (seq_line.NEXTVAL, '사출 1라인', 'INJECTION')")
            execute("INSERT INTO supplier (supplier_id, supplier_name) VALUES (seq_supplier.NEXTVAL, '한빛수지')")
            val lineOfEq01 = ordered("SELECT line_id FROM equipment WHERE equipment_code = 'eq01'")

            // when
            runSeed()

            // then: 설비는 먼저 있던 라인에 그대로 붙어 있고, 재주문 기준은 원자재마다 한 줄이다
            assertThat(ordered("SELECT line_id FROM equipment WHERE equipment_code = 'eq01'")).isEqualTo(lineOfEq01)
            assertThat(counts()).containsEntry("item_replenishment", 6L)
        }

        @Test
        fun `다시 넣어도 이미 있는 줄은 번호를 쓰지 않는다`() {
            // given: 시퀀스는 되돌아가지 않으므로 다시 넣기 앞뒤에 하나씩 받아 그 차이를 본다
            val before = SEQUENCES.map { nextValue(it) }

            // when
            runSeed()

            // then: 다시 넣으며 번호를 쓰지 않았으면 앞뒤의 차이가 1 이다
            val after = SEQUENCES.map { nextValue(it) }
            assertThat(after.zip(before) { a, b -> a - b }).containsOnly(1L)
        }

        @Test
        fun `문서의 기준정보가 모두 들어간다`() {
            // given: master-data.md 의 품목 38, 라인 5, 설비 20, 금형 16 과 받침대 16, 교대 2, 고객 2, 공급사 3, 원자재 6.
            // BOM 은 성형품마다 수지와 마스터배치, 완제품마다 성형품과 클립이라 16 x 4 = 64. 코드를 잘못 쓰면 줄이 조용히 빠지므로 센다
            // 금형-설비는 시뮬레이터와 같은지를 아래에서 따로 본다

            // when
            val counts = counts()

            // then
            assertThat(counts).containsAllEntriesOf(
                mapOf(
                    "item" to 38L,
                    "bom" to 64L,
                    "line" to 5L,
                    "equipment" to 20L,
                    "mold" to 32L,
                    "shift" to 2L,
                    "customer" to 2L,
                    "supplier" to 3L,
                    "item_replenishment" to 6L,
                ),
            )
        }

        @Test
        fun `번호가 문서의 순서대로 붙는다`() {
            // given: 사출 1라인이 1번, eq01 이 1번처럼 DB 를 직접 볼 때 헷갈리지 않게 한다. 테스트의 DB 는 시퀀스가 이미 나아가 있어 순서만 본다
            val lines = listOf("사출 1라인", "사출 2라인", "사출 3라인", "조립 1라인", "조립 2라인")
            val machines = factoryList("machines").map { it["code"] as String }
            val molds = (factoryList("molds") + factoryList("jigs")).map { it["code"] as String }
            val semis = factoryList("molds").map { it["item"] as String }
            val items = semis.map { "F-${it.removePrefix("S-")}" } + semis + RAW_ITEMS

            // when
            val actual = listOf(
                ordered("SELECT line_name FROM line ORDER BY line_id"),
                ordered("SELECT equipment_code FROM equipment ORDER BY equipment_id"),
                ordered("SELECT mold_code FROM mold ORDER BY mold_id"),
                ordered("SELECT item_code FROM item ORDER BY item_id"),
            )

            // then
            assertThat(actual).containsExactly(lines, machines, molds, items)
        }

        @Test
        fun `완제품마다 성형품 하나가 들어간다`() {
            // given: 완제품 F-X 는 성형품 S-X 하나로 만든다

            // when
            val actual = pairs(
                """
                SELECT p.item_code, c.item_code || '|' || b.qty_per
                FROM bom b
                JOIN item p ON p.item_id = b.parent_item_id
                JOIN item c ON c.item_id = b.child_item_id
                WHERE p.item_type = 'FINISHED' AND c.item_type = 'SEMI'
                """,
            )

            // then
            assertThat(actual).hasSize(16)
            assertThat(actual).allSatisfy { finished, semi -> assertThat(semi).isEqualTo("S-${finished.removePrefix("F-")}|1") }
        }

        @Test
        fun `근무 달력은 2025년부터 2056년까지 모든 날이 일하는 날이다`() {
            // given: 배속 288 에서 시계가 2026-12 에 시작하면 약 30년(실제 약 38일)을 버틴다(2026-12-05에 사용자가 정함)
            val first = LocalDate.of(2025, 1, 1)
            val last = LocalDate.of(2056, 12, 31)

            // when
            val row = connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT MIN(work_date), MAX(work_date), COUNT(*), COUNT(CASE WHEN is_working_day THEN 1 END) FROM work_calendar",
                ).use { rs ->
                    rs.next()
                    listOf(rs.getDate(1).toLocalDate(), rs.getDate(2).toLocalDate(), rs.getLong(3), rs.getLong(4))
                }
            }

            // then
            val days = first.datesUntil(last.plusDays(1)).count()
            assertThat(row).containsExactly(first, last, days, days)
        }
    }

    @Nested
    @DisplayName("시뮬레이터와 같은 것")
    inner class SameAsSimulator {

        @Test
        fun `설비의 라인과 형체력이 시뮬레이터와 같다`() {
            // given
            val expected = factoryList("machines").associate { it["code"] as String to "${it["line"]}|${it["tonnage"] ?: "-"}" }

            // when
            val actual = pairs(
                """
                SELECT e.equipment_code, l.line_name || '|' || NVL(TO_CHAR(e.tonnage), '-')
                FROM equipment e JOIN line l ON l.line_id = e.line_id
                """,
            )

            // then
            assertThat(actual).isEqualTo(expected)
        }

        @Test
        fun `금형과 받침대의 품목과 캐비티가 시뮬레이터와 같다`() {
            // given: 받침대의 캐비티는 1 이다
            val expected = (factoryList("molds") + factoryList("jigs"))
                .associate { it["code"] as String to "${it["item"]}|${it["cavity"] ?: 1}" }

            // when
            val actual = pairs(
                """
                SELECT m.mold_code, i.item_code || '|' || m.cavity_count
                FROM mold m JOIN item i ON i.item_id = m.item_id
                """,
            )

            // then
            assertThat(actual).isEqualTo(expected)
        }

        @Test
        fun `금형을 올리는 설비와 사이클 타임이 시뮬레이터와 같다`() {
            // given: 보조 설비는 behavior.yaml 의 배율만큼 길다
            val factor = BigDecimal(behavior()["backup_cycle_factor"].toString())
            val expected = (factoryList("molds") + factoryList("jigs")).flatMap { mold ->
                val cycle = BigDecimal(mold["cycle_s"].toString())
                val backupCycle = cycle.multiply(factor).setScale(2, RoundingMode.HALF_UP)
                strings(mold["primary"]).map { "${mold["code"]}@$it" to cycle.setScale(2) } +
                    strings(mold["backup"]).map { "${mold["code"]}@$it" to backupCycle }
            }.associate { (key, cycle) -> key to cycle.toPlainString() }

            // when
            val actual = pairs(
                """
                SELECT m.mold_code || '@' || e.equipment_code, TO_CHAR(me.std_cycle_time_sec, 'FM9999990.00')
                FROM mold_equipment me
                JOIN mold m ON m.mold_id = me.mold_id
                JOIN equipment e ON e.equipment_id = me.equipment_id
                """,
            )

            // then
            assertThat(actual).isEqualTo(expected)
        }

        @Test
        fun `성형품마다 수지와 마스터배치가 시뮬레이터와 같다`() {
            // given
            val expected = factoryList("molds").flatMap { mold ->
                listOf("resin", "masterbatch").map { key ->
                    @Suppress("UNCHECKED_CAST")
                    val material = mold[key] as Map<String, Any>
                    "${mold["item"]}>${material["material"]}" to BigDecimal(material["kg"].toString()).setScale(3).toPlainString()
                }
            }.toMap()

            // when: 원자재가 하위인 줄
            val actual = pairs(
                """
                SELECT p.item_code || '>' || c.item_code, TO_CHAR(b.qty_per, 'FM9999990.000')
                FROM bom b
                JOIN item p ON p.item_id = b.parent_item_id
                JOIN item c ON c.item_id = b.child_item_id
                WHERE c.item_type = 'RAW' AND p.item_type = 'SEMI'
                """,
            )

            // then
            assertThat(actual).isEqualTo(expected)
        }

        @Test
        fun `불량 유형이 시뮬레이터와 같다`() {
            // given
            val expected = factoryList("defect_types").associate { it["code"] as String to "${it["startup"] ?: false}" }

            // when
            val actual = pairs("SELECT defect_type_code, CASE WHEN is_startup_scrap THEN 'true' ELSE 'false' END FROM defect_type")

            // then
            assertThat(actual).isEqualTo(expected)
        }
    }

    // 파일은 PL/SQL 블록 하나이고 Flyway 를 위해 끝에 / 가 있다. JDBC 로는 / 를 떼고 블록을 그대로 보낸다
    private fun runSeed() {
        val block = ClassPathResource(SEED).getContentAsString(Charsets.UTF_8).trimEnd().removeSuffix("/")
        connection.createStatement().use { it.execute(block) }
    }

    private fun execute(sql: String) {
        connection.createStatement().use { it.execute(sql) }
    }

    private fun nextValue(sequence: String): Long =
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT $sequence.NEXTVAL FROM dual").use { rs ->
                rs.next()
                rs.getLong(1)
            }
        }

    private fun ordered(sql: String): List<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { rs ->
                buildList {
                    while (rs.next()) add(rs.getString(1))
                }
            }
        }

    private fun counts(): Map<String, Long> =
        TABLES.associateWith { table ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT COUNT(*) FROM $table").use { rs ->
                    rs.next()
                    rs.getLong(1)
                }
            }
        }

    private fun pairs(sql: String): Map<String, String> =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { rs ->
                buildMap {
                    while (rs.next()) put(rs.getString(1), rs.getString(2))
                }
            }
        }

    private fun strings(value: Any?): List<String> = (value as List<*>).map { it.toString() }

    @Suppress("UNCHECKED_CAST")
    private fun factoryList(key: String): List<Map<String, Any>> = yaml(FACTORY_YAML)[key] as List<Map<String, Any>>

    private fun behavior(): Map<String, Any> = yaml(BEHAVIOR_YAML)

    private fun yaml(path: Path): Map<String, Any> = Files.newBufferedReader(path).use { Yaml().load(it) }

    companion object {
        private const val SEED = "db/seed/R__master_data.sql"

        // core 의 테스트는 core/ 에서 돈다. 시뮬레이터의 기준정보와 같은지 보려고 저장소의 옆 폴더를 읽는다
        private val FACTORY_YAML: Path = Path.of("../simulator/data/factory.yaml")
        private val BEHAVIOR_YAML: Path = Path.of("../simulator/data/behavior.yaml")

        // master-data.md 의 원자재 표의 순서
        private val RAW_ITEMS = listOf("R-PP", "R-ASA", "R-MB-BK", "R-MB-GY", "R-CLIP-A", "R-CLIP-B")

        private val SEQUENCES = listOf("seq_item", "seq_line", "seq_equipment", "seq_mold", "seq_shift", "seq_customer", "seq_supplier")

        private val TABLES = listOf(
            "item", "bom", "line", "equipment", "mold", "mold_equipment",
            "shift", "work_calendar", "customer", "supplier", "defect_type", "item_replenishment",
        )
    }
}
