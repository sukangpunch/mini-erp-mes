package com.minierp.core.foundation.convention

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods
import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 계층과 패키지의 규칙(code-convention.md, project-structure.md)을 컴파일된 클래스에서 검사한다.
 *
 * 이 규칙들은 어겨도 컴파일과 다른 테스트가 알려 주지 않는다. src/main 의 클래스만 본다.
 * 규칙 문서를 고치면 이 테스트도 함께 고친다.
 */
class LayerDependencyUnitTest {

    @Nested
    @DisplayName("계층 사이의 방향")
    inner class Direction {

        @Test
        fun `안쪽 계층은 바깥쪽 계층을 알지 못한다`() {
            // given: Controller → Facade → Service → Mapper 의 순서
            // 패키지는 core 안의 것으로 좁힌다. 라이브러리에 같은 이름의 패키지가 있어도 걸리지 않게 한다
            val rules = listOf(
                noClasses().that().resideInAPackage(MAPPER)
                    .should().dependOnClassesThat().resideInAnyPackage(SERVICE, FACADE, CONTROLLER),
                noClasses().that().resideInAPackage(SERVICE)
                    .should().dependOnClassesThat().resideInAnyPackage(FACADE, CONTROLLER),
                noClasses().that().resideInAPackage(FACADE)
                    .should().dependOnClassesThat().resideInAPackage(CONTROLLER),
            )

            // when & then
            rules.forEach { it.check(MAIN_CLASSES) }
        }

        @Test
        fun `매퍼를 쓰는 것은 서비스뿐이다`() {
            // given: SQL 을 부르는 곳이 서비스로 모여야 트랜잭션의 경계와 단위 테스트의 목이 한 계층에서 정해진다
            val rule = noClasses().that().resideInAnyPackage(CONTROLLER, FACADE)
                .should().dependOnClassesThat().resideInAPackage(MAPPER)

            // when & then
            rule.check(MAIN_CLASSES)
        }

        @Test
        fun `서비스는 다른 업무의 서비스와 매퍼를 쓰지 않는다`() {
            // given: 여러 업무를 엮는 것은 파사드의 일이다
            val services = MAIN_CLASSES.filter { it.layer() == "service" }

            // when
            val problems = services.flatMap { service ->
                service.directDependenciesFromSelf
                    .map { it.targetClass }
                    .filter { it.layer() in setOf("service", "mapper") && it.business() != service.business() }
                    .map { "${service.simpleName} 이 다른 업무의 ${it.simpleName} 을 쓴다" }
                    .distinct()
            }

            // then
            assertThat(services).isNotEmpty()
            assertThat(problems).isEmpty()
        }
    }

    @Nested
    @DisplayName("클래스의 자리")
    inner class Location {

        @Test
        fun `계층의 이름으로 끝나는 클래스는 그 계층의 패키지에 있다`() {
            // given: 테스트의 유무를 보는 검사(LayerTestPresenceUnitTest)는 패키지로 층을 가린다. 자리가 틀리면 그 검사를 비켜 간다
            val rules = listOf("Controller" to "controller", "Facade" to "facade", "Service" to "service", "Mapper" to "mapper")
                .map { (suffix, packageName) ->
                    classes().that().haveSimpleNameEndingWith(suffix)
                        .should().resideInAPackage("$BASE_PACKAGE.*.$packageName")
                        // 아직 그 계층의 클래스가 없어도 실패하지 않는다
                        .allowEmptyShould(true)
                }

            // when & then
            rules.forEach { it.check(MAIN_CLASSES) }
        }
    }

    @Nested
    @DisplayName("쓰지 않기로 한 것")
    inner class Forbidden {

        @Test
        fun `지금은 Clock 에서 얻고 인자 없는 now 를 부르지 않는다`() {
            // given: 인자 없이 부르면 테스트의 멈춘 시계가 통하지 않는다
            val rules = listOf(LocalDateTime::class.java, LocalDate::class.java, LocalTime::class.java, Instant::class.java)
                .map { noClasses().should().callMethod(it, "now") }

            // when & then
            rules.forEach { it.check(MAIN_CLASSES) }
        }

        @Test
        fun `매퍼의 SQL 은 XML 에 쓰고 애노테이션에 쓰지 않는다`() {
            // given: 테스트 전용 매퍼(fixture)는 애노테이션에 쓴다. 그것은 src/test 에 있어 여기서 보지 않는다
            val rules = listOf(Select::class.java, Insert::class.java, Update::class.java, Delete::class.java)
                .map { noMethods().should().beAnnotatedWith(it) }

            // when & then
            rules.forEach { it.check(MAIN_CLASSES) }
        }
    }

    // com.minierp.core.salesorder.service.SalesOrderService 의 계층은 service, 업무는 salesorder 다
    private fun JavaClass.layer(): String? =
        packageName.takeIf { it.startsWith("$BASE_PACKAGE.") }?.substringAfterLast('.')

    private fun JavaClass.business(): String? =
        packageName.takeIf { it.startsWith("$BASE_PACKAGE.") }?.removePrefix("$BASE_PACKAGE.")?.substringBefore('.')

    companion object {
        private const val BASE_PACKAGE = "com.minierp.core"
        private const val CONTROLLER = "$BASE_PACKAGE.*.controller.."
        private const val FACADE = "$BASE_PACKAGE.*.facade.."
        private const val SERVICE = "$BASE_PACKAGE.*.service.."
        private const val MAPPER = "$BASE_PACKAGE.*.mapper.."

        // 클래스를 읽는 데 시간이 걸려 한 번만 읽는다
        private val MAIN_CLASSES: JavaClasses = ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(BASE_PACKAGE)
    }
}
