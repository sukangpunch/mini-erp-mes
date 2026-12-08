package com.minierp.core.foundation.convention

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.Test

/**
 * 모듈 사이의 방향(docs/plan/erp-mes-modules.md 의 방향 규칙)을 컴파일된 클래스에서 검사한다.
 *
 * flow 는 erp 와 mes 를, mes 는 erp 의 공개 창구만, erp 는 공통만, 공통은 공통끼리만 쓴다.
 * 화살표가 한 방향이어야 서로가 서로를 부르는 고리가 생기지 않는다. src/main 의 클래스만 본다.
 * 검사할 패키지에 클래스가 하나도 없으면 ArchUnit 이 실패하므로, 모듈이 비거나 이름이 바뀌면 여기서 알 수 있다.
 */
class ModuleDependencyUnitTest {

    @Test
    fun `erp 는 mes 와 flow 를 모른다`() {
        // given: 본사는 공장의 일정을 들여다보지 않는다. ERP 를 부르는 것은 flow 와 mes 다
        val rule = noClasses().that().resideInAPackage(ERP)
            .should().dependOnClassesThat().resideInAnyPackage(MES, FLOW)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `mes 는 flow 를 모른다`() {
        // given: flow 가 mes 를 부른다. 계획이 끝났다는 소식처럼 mes 가 들어야 하는 것은 공통(gameclock)에 둔다
        val rule = noClasses().that().resideInAPackage(MES)
            .should().dependOnClassesThat().resideInAPackage(FLOW)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `mes 는 erp 의 공개 창구만 쓰고 매퍼와 파사드와 컨트롤러는 쓰지 않는다`() {
        // given: 공개 창구는 서비스와 그것이 주고받는 domain, dto.internal, 오류 코드다
        // 매퍼를 직접 쓰면 재고 이동과 현재고를 함께 고치는 ERP 의 규칙을 건너뛸 수 있다
        val rule = noClasses().that().resideInAPackage(MES)
            .should().dependOnClassesThat().resideInAnyPackage(ERP_MAPPER, ERP_FACADE, ERP_CONTROLLER)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `공통은 erp 와 mes 와 flow 를 모른다`() {
        // given: 공통(global, master, gameclock)은 모두가 쓰는 바닥이라 위의 모듈을 알면 고리가 생긴다
        val rule = noClasses().that().resideInAnyPackage(GLOBAL, MASTER, GAMECLOCK)
            .should().dependOnClassesThat().resideInAnyPackage(ERP, MES, FLOW)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    companion object {
        private const val BASE_PACKAGE = "com.minierp.core"
        private const val ERP = "$BASE_PACKAGE.erp.."
        private const val MES = "$BASE_PACKAGE.mes.."
        private const val FLOW = "$BASE_PACKAGE.flow.."
        private const val GLOBAL = "$BASE_PACKAGE.global.."
        private const val MASTER = "$BASE_PACKAGE.master.."
        private const val GAMECLOCK = "$BASE_PACKAGE.gameclock.."
        private const val ERP_MAPPER = "$BASE_PACKAGE.erp..mapper.."
        private const val ERP_FACADE = "$BASE_PACKAGE.erp..facade.."
        private const val ERP_CONTROLLER = "$BASE_PACKAGE.erp..controller.."

        // 클래스를 읽는 데 시간이 걸려 한 번만 읽는다
        private val MAIN_CLASSES: JavaClasses = ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(BASE_PACKAGE)
    }
}
