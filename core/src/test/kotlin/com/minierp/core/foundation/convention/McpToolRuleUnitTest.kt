package com.minierp.core.foundation.convention

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.domain.JavaMethod
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.ArchCondition
import com.tngtech.archunit.lang.ConditionEvents
import com.tngtech.archunit.lang.SimpleConditionEvent
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods
import org.junit.jupiter.api.Test
import org.springframework.ai.mcp.annotation.McpTool

/**
 * MCP 도구의 자리와 오류 처리를 컴파일된 클래스에서 검사한다.
 *
 * 도구가 toolCall 로 감싸지 않으면 업무 오류가 아닌 예외(SQL, 접속 주소)의 글이 에이전트에게 그대로 간다.
 * 도구가 mcp 의 tool 패키지에 Tools 라는 이름으로 있어야 층마다 테스트를 보는 검사(LayerTestPresenceUnitTest)가 그 도구를 찾는다.
 * 보는 것은 toolCall 을 부르는가까지다. 메서드의 모든 일을 그 안에서 하는지는 리뷰에서 본다.
 */
class McpToolRuleUnitTest {

    @Test
    fun `도구는 mcp 의 tool 패키지에 Tools 로 끝나는 클래스에 있다`() {
        // given
        val rule = methods().that().areAnnotatedWith(McpTool::class.java)
            .should().beDeclaredInClassesThat().resideInAPackage(TOOL_PACKAGE)
            .andShould().beDeclaredInClassesThat().haveSimpleNameEndingWith("Tools")

        // when & then
        rule.check(MAIN_CLASSES)
    }

    @Test
    fun `도구는 toolCall 로 감싸 업무 오류가 아닌 예외의 글을 숨긴다`() {
        // given
        val rule = methods().that().areAnnotatedWith(McpTool::class.java)
            .should(callToolCall())

        // when & then
        rule.check(MAIN_CLASSES)
    }

    private fun callToolCall(): ArchCondition<JavaMethod> =
        object : ArchCondition<JavaMethod>("toolCall 을 부른다") {
            override fun check(method: JavaMethod, events: ConditionEvents) {
                val calls = method.methodCallsFromSelf.any {
                    it.targetOwner.name == TOOL_CALL_OWNER && it.name == TOOL_CALL_NAME
                }
                events.add(SimpleConditionEvent(method, calls, "${method.fullName} 이 toolCall 을 부르지 않는다"))
            }
        }

    companion object {
        private const val BASE_PACKAGE = "com.minierp.core"
        private const val TOOL_PACKAGE = "$BASE_PACKAGE.mcp..tool"
        private const val TOOL_CALL_OWNER = "$BASE_PACKAGE.mcp.support.ToolCallKt"
        private const val TOOL_CALL_NAME = "toolCall"

        private val MAIN_CLASSES: JavaClasses = ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(BASE_PACKAGE)
    }
}
