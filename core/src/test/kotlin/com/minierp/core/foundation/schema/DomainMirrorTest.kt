package com.minierp.core.foundation.schema

import com.minierp.core.CoreApplication
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.domain.MirrorsTable
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.context.annotation.Import
import org.springframework.core.type.filter.AnnotationTypeFilter
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor

/**
 * 도메인 타입이 자기가 나타내는 테이블과 같은 칸을 가지는지 실제 Oracle 과 맞춰 본다.
 *
 * MyBatis 는 클래스와 테이블이 달라도 알려 주지 않는다. 틀린 칸을 읽는 SQL 이 실행될 때에야 드러난다.
 * 그래서 @MirrorsTable 이 붙은 타입을 모두 찾아 칸의 이름, 빈 값을 허용하는지, 타입의 종류를 테이블과 견준다.
 * 스키마 파일로 칸을 더하고 도메인 타입을 고치지 않으면(또는 그 반대면) 이 테스트가 실패한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class DomainMirrorTest {

    @Autowired
    lateinit var columnMapper: TableColumnProbeMapper

    @Test
    fun `도메인 타입의 칸은 자기가 나타내는 테이블의 칸과 같다`() {
        // given
        val domainTypes = findDomainTypes()

        // when: 타입마다 테이블과 어긋나는 곳을 모은다
        val problems = domainTypes.flatMap { type ->
            val table = checkNotNull(type.findAnnotation<MirrorsTable>()).value
            val columns = columnMapper.findColumns(table.uppercase()).associateBy { it.columnName.lowercase() }
            val properties = checkNotNull(type.primaryConstructor).parameters.associateBy { checkNotNull(it.name).toSnakeCase() }

            buildList {
                if (table != table.lowercase()) add("${type.simpleName}: 테이블 이름은 소문자로 적는다 ($table)")
                if (columns.isEmpty()) add("${type.simpleName}: 테이블 $table 이 없다")
                // 생성자 밖에 따로 선언한 칸이 있으면 테이블에 없는 상태를 들고 다니는 것이다
                (type.memberProperties.map { it.name }.toSet() - properties.values.map { it.name }.toSet())
                    .forEach { add("${type.simpleName}: 생성자 밖에 선언한 칸 $it 이 있다. 도메인 타입은 테이블의 칸만 가진다") }
                (columns.keys - properties.keys).forEach { add("${type.simpleName}: 테이블 $table 의 칸 $it 이 타입에 없다") }
                (properties.keys - columns.keys).forEach { add("${type.simpleName}: 칸 $it 이 테이블 $table 에 없다") }
                (columns.keys intersect properties.keys).forEach { name ->
                    val column = columns.getValue(name)
                    val property = properties.getValue(name)
                    val kotlinType = property.type.classifier as KClass<*>

                    if (column.isNullable != property.type.isMarkedNullable) {
                        add(
                            "${type.simpleName}.${property.name}: 테이블은 빈 값을 ${if (column.isNullable) "허용" else "막"}는데 " +
                                "타입은 ${if (property.type.isMarkedNullable) "? 가 붙어 있다" else "? 가 없다"}",
                        )
                    }
                    if (!column.accepts(kotlinType)) {
                        add("${type.simpleName}.${property.name}: 테이블의 ${column.describe()} 을(를) ${kotlinType.simpleName} 으로 받는다")
                    }
                }
            }
        }

        // then
        assertThat(domainTypes).describedAs("@MirrorsTable 이 붙은 타입을 하나도 찾지 못했다").isNotEmpty()
        assertThat(problems).isEmpty()
    }

    @Test
    fun `테이블 하나를 두 타입이 나타내지 않는다`() {
        // given: 따로 준비할 것이 없다

        // when
        val tableToTypes = findDomainTypes()
            .groupBy({ checkNotNull(it.findAnnotation<MirrorsTable>()).value.lowercase() }, { it.simpleName })

        // then
        assertThat(tableToTypes.filterValues { it.size > 1 }).isEmpty()
    }

    private fun findDomainTypes(): List<KClass<*>> {
        val scanner = ClassPathScanningCandidateComponentProvider(false)
        scanner.addIncludeFilter(AnnotationTypeFilter(MirrorsTable::class.java))

        return scanner.findCandidateComponents(CoreApplication::class.java.packageName)
            .map { Class.forName(it.beanClassName).kotlin }
            .sortedBy { it.simpleName }
    }

    private fun String.toSnakeCase() = replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()
}

data class TableColumnProbe(
    val columnName: String,
    val dataType: String,
    val dataPrecision: Int?,
    val dataScale: Int?,
    val nullable: String,
) {
    val isNullable get() = nullable == "Y"

    /** 이 칸의 값을 그 Kotlin 타입으로 받아도 되는가. 규칙은 code-convention.md 의 "DTO와 도메인 타입"에 있다. */
    fun accepts(kotlinType: KClass<*>): Boolean = when {
        // 소수가 있는 수는 BigDecimal, 없는 수는 Long. Int 는 9자리까지만 담으므로 그보다 큰 칸에는 쓰지 않는다
        dataType == "NUMBER" && (dataScale ?: 0) > 0 -> kotlinType == BigDecimal::class
        dataType == "NUMBER" -> kotlinType == Long::class || (kotlinType == Int::class && (dataPrecision ?: MAX_DIGITS) <= INT_DIGITS)
        // 글자는 String 이거나, 검사 제약으로 값을 제한한 칸이면 enum
        dataType.startsWith("VARCHAR2") || dataType == "CHAR" -> kotlinType == String::class || kotlinType.isSubclassOf(Enum::class)
        // 4000바이트를 넘을 수 있는 글자(호출 기록의 넘긴 값)
        dataType == "CLOB" -> kotlinType == String::class
        dataType == "DATE" -> kotlinType == LocalDate::class
        dataType.startsWith("TIMESTAMP") -> kotlinType == LocalDateTime::class
        dataType == "BOOLEAN" -> kotlinType == Boolean::class
        // 문서 조각의 좌표. 드라이버가 float 배열로 주고받는다
        dataType == "VECTOR" -> kotlinType == FloatArray::class
        else -> false
    }

    fun describe() = if (dataType == "NUMBER") "NUMBER(${dataPrecision ?: "*"},${dataScale ?: 0})" else dataType

    companion object {
        private const val INT_DIGITS = 9
        private const val MAX_DIGITS = 38
    }
}

/** 테이블의 칸을 Oracle 의 사전(user_tab_columns)에서 읽는 테스트 전용 매퍼. */
@Mapper
interface TableColumnProbeMapper {

    @Select(
        """
        SELECT column_name, data_type, data_precision, data_scale, nullable
        FROM user_tab_columns
        WHERE table_name = #{tableName}
        ORDER BY column_id
        """,
    )
    fun findColumns(tableName: String): List<TableColumnProbe>
}
