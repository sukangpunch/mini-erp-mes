package com.minierp.core.foundation.convention

import com.tngtech.archunit.base.DescribedPredicate.not
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage
import com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import org.junit.jupiter.api.Test

/**
 * 모듈 사이의 방향(docs/plan/erp-mes-modules.md 의 방향 규칙)을 컴파일된 클래스에서 검사한다.
 *
 * flow 는 erp 와 mes 를, mes 는 erp 의 공개 창구만, mcp 는 erp 와 mes 의 공개 창구만, erp 와 auth 는 공통만, 공통은 공통끼리만 쓴다.
 * mcp 와 auth 는 아무도 모른다.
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
    fun `mes 는 erp 의 공개 창구만 쓴다`() {
        // given: 공개 창구는 서비스와 그것이 주고받는 domain, dto.internal, 오류 코드다. 그 밖(매퍼, 파사드, 컨트롤러, 계산, API 의 DTO)은 막는다
        // 매퍼를 직접 쓰면 재고 이동과 현재고를 함께 고치는 ERP 의 규칙을 건너뛸 수 있다
        val outsideWindow = resideInAPackage(ERP).and(not(resideInAnyPackage(*ERP_WINDOW)))
        val rule = noClasses().that().resideInAPackage(MES)
            .should().dependOnClassesThat(outsideWindow)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `mcp 는 erp 와 mes 의 공개 창구만 쓰고 flow 를 모른다`() {
        // given: mcp 는 에이전트에게 여는 창구다. 공개 창구만 쓰면 나중에 별도 서버로 떼어 낼 때 서비스 호출만 바꾸면 된다
        // (2026-12-11에 사용자가 정함)
        val outsideWindow = resideInAnyPackage(ERP, MES).and(not(resideInAnyPackage(*ERP_WINDOW, *MES_WINDOW)))
        val rule = noClasses().that().resideInAPackage(MCP)
            .should().dependOnClassesThat(outsideWindow.or(resideInAPackage(FLOW)))

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `mcp 밖의 누구도 mcp 를 모른다`() {
        // given: 업무는 에이전트의 창구가 있는지 몰라야 창구를 떼어 내도 업무가 그대로다
        val rule = noClasses().that().resideInAnyPackage(ERP, MES, FLOW, GLOBAL, MASTER, GAMECLOCK, AUTH)
            .should().dependOnClassesThat().resideInAPackage(MCP)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `auth 밖의 누구도 auth 를 모른다`() {
        // given: 로그인이 필요한 주소는 auth 의 보안 설정이 문 앞에서 막는다. 누가 불렀는지는 Spring Security 의 Jwt 에서 꺼낸다
        // 로그인 방식을 바꿔도 업무와 MCP 도구는 그대로다(AUTH-04, 2026-12-17에 사용자가 정함)
        val rule = noClasses().that().resideInAnyPackage(ERP, MES, FLOW, MCP, GLOBAL, MASTER, GAMECLOCK)
            .should().dependOnClassesThat().resideInAPackage(AUTH)

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `auth 는 공통만 쓴다`() {
        // given: 문지기는 업무를 몰라야 업무가 바뀌어도 문이 그대로다
        val rule = noClasses().that().resideInAPackage(AUTH)
            .should().dependOnClassesThat().resideInAnyPackage(ERP, MES, FLOW, MCP)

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
        private const val MCP = "$BASE_PACKAGE.mcp.."
        private const val GLOBAL = "$BASE_PACKAGE.global.."
        private const val MASTER = "$BASE_PACKAGE.master.."
        private const val GAMECLOCK = "$BASE_PACKAGE.gameclock.."
        private const val AUTH = "$BASE_PACKAGE.auth.."
        private val ERP_WINDOW = arrayOf(
            "$BASE_PACKAGE.erp.*.service..",
            "$BASE_PACKAGE.erp.*.domain..",
            "$BASE_PACKAGE.erp.*.dto.internal..",
            "$BASE_PACKAGE.erp.*.exception..",
        )
        private val MES_WINDOW = arrayOf(
            "$BASE_PACKAGE.mes.*.service..",
            "$BASE_PACKAGE.mes.*.domain..",
            "$BASE_PACKAGE.mes.*.dto.internal..",
            "$BASE_PACKAGE.mes.*.exception..",
        )

        // 클래스를 읽는 데 시간이 걸려 한 번만 읽는다
        private val MAIN_CLASSES: JavaClasses = ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(BASE_PACKAGE)
    }
}
