package com.minierp.core

import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * MyBatis가 Kotlin의 data class를 조회 결과로 받는 방식을 확인한다.
 * 빈 생성자를 만들어 넣는 플러그인(no-arg) 없이, 칸 이름과 생성자 인자의 이름을 맞춰 생성자를 부르는 방식이다.
 * 이 테스트가 깨지면 core의 조회 타입 규칙(code-convention.md)을 다시 봐야 한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class DataClassMappingIntegrationTest {

    @Autowired
    lateinit var mapper: MappingProbeMapper

    @Test
    fun `글자와 숫자와 enum을 val만 있는 data class로 받는다`() {
        // given
        mapper.insertItem(ItemProbe(itemId = 1, itemCode = "S-1", itemName = "성형품", itemType = ItemTypeProbe.SEMI, unit = "EA"))

        // when
        val item = mapper.selectItem(1)

        // then
        assertThat(item).isEqualTo(ItemProbe(1, "S-1", "성형품", ItemTypeProbe.SEMI, "EA"))
    }

    @Test
    fun `칸의 순서가 생성자와 달라도 이름으로 맞춘다`() {
        // given
        mapper.insertItem(ItemProbe(itemId = 1, itemCode = "S-1", itemName = "성형품", itemType = ItemTypeProbe.SEMI, unit = "EA"))

        // when: SELECT 의 순서를 생성자와 다르게 쓴다.
        // arg-name-based-constructor-auto-mapping 이 꺼져 있으면 순서대로 넣으려다 실패한다
        val item = mapper.selectItemInDifferentOrder(1)

        // then
        assertThat(item).isEqualTo(ItemProbe(1, "S-1", "성형품", ItemTypeProbe.SEMI, "EA"))
    }

    @Test
    fun `비어 있는 칸은 null이 될 수 있는 타입으로 받는다`() {
        // given
        mapper.insertLine()
        mapper.insertEquipment(equipmentId = 1, tonnage = 350)
        mapper.insertEquipment(equipmentId = 2, tonnage = null)

        // when & then
        assertThat(mapper.selectEquipment(1)).isEqualTo(EquipmentProbe(1, "eq1", 350))
        assertThat(mapper.selectEquipment(2)).isEqualTo(EquipmentProbe(2, "eq2", null))
    }

    @Test
    fun `소수와 날짜와 시각과 참거짓을 받는다`() {
        // when
        val row = mapper.selectTypes()

        // then
        assertThat(row.ratio).isEqualByComparingTo(BigDecimal("0.9700"))
        assertThat(row.workDate).isEqualTo(LocalDate.of(2026, 11, 24))
        assertThat(row.occurredAt).isEqualTo(LocalDateTime.of(2026, 11, 24, 6, 0, 30, 123_000_000))
        assertThat(row.isWorkingDay).isTrue()
    }

    @Test
    fun `줄이 없으면 null을 돌려준다`() {
        // when & then
        assertThat(mapper.selectItem(999)).isNull()
    }
}

enum class ItemTypeProbe { RAW, SEMI, FINISHED }

data class ItemProbe(
    val itemId: Long,
    val itemCode: String,
    val itemName: String,
    val itemType: ItemTypeProbe,
    val unit: String,
)

data class EquipmentProbe(
    val equipmentId: Long,
    val equipmentCode: String,
    val tonnage: Int?,
)

data class TypesProbe(
    val ratio: BigDecimal,
    val workDate: LocalDate,
    val occurredAt: LocalDateTime,
    val isWorkingDay: Boolean,
)

/** 테스트 전용 매퍼. 실제 매퍼의 SQL은 XML에 쓴다(mapper-sql.md). */
@Mapper
interface MappingProbeMapper {

    @Insert(
        """
        INSERT INTO item (item_id, item_code, item_name, item_type, unit)
        VALUES (#{itemId}, #{itemCode}, #{itemName}, #{itemType}, #{unit})
        """,
    )
    fun insertItem(item: ItemProbe)

    @Select("SELECT item_id, item_code, item_name, item_type, unit FROM item WHERE item_id = #{itemId}")
    fun selectItem(itemId: Long): ItemProbe?

    @Select("SELECT unit, item_type, item_name, item_code, item_id FROM item WHERE item_id = #{itemId}")
    fun selectItemInDifferentOrder(itemId: Long): ItemProbe?

    @Insert("INSERT INTO line (line_id, line_name, line_type) VALUES (1, '사출 1라인', 'INJECTION')")
    fun insertLine()

    @Insert(
        """
        INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name, tonnage)
        VALUES (#{equipmentId}, 1, 'eq' || #{equipmentId}, '설비', #{tonnage})
        """,
    )
    fun insertEquipment(
        equipmentId: Long,
        tonnage: Int?,
    )

    @Select("SELECT equipment_id, equipment_code, tonnage FROM equipment WHERE equipment_id = #{equipmentId}")
    fun selectEquipment(equipmentId: Long): EquipmentProbe?

    @Select(
        """
        SELECT CAST(0.97 AS NUMBER(5,4)) AS ratio,
               DATE '2026-11-24' AS work_date,
               TIMESTAMP '2026-11-24 06:00:30.123' AS occurred_at,
               TRUE AS is_working_day
        FROM dual
        """,
    )
    fun selectTypes(): TypesProbe
}
