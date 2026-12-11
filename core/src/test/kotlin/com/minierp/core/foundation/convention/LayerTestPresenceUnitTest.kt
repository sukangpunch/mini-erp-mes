package com.minierp.core.foundation.convention

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.core.io.support.PathMatchingResourcePatternResolver

/**
 * 층마다 정해진 이름의 테스트 클래스가 있는지 본다.
 *
 * "Controller, Facade, Service, Mapper, Tools 마다 테스트를 둔다"는 규격(test-convention.md)은 빠뜨려도 컴파일과 다른 테스트가 알려 주지 않는다.
 * 그래서 다섯 층의 클래스를 모두 찾아, 같은 패키지에 정해진 이름의 테스트 클래스가 있는지 견준다.
 * 클래스를 만들고 테스트를 쓰지 않으면 이 테스트가 실패한다.
 *
 * 보는 것은 테스트 클래스가 있는가까지다. 그 안의 테스트가 갈래를 모두 다루는지는 보지 못한다.
 * 계산만 하는 클래스와 그 밖의 빈은 이름과 위치로 가려낼 수 없어 보지 않는다.
 *
 * 같은 대응을 파일을 쓰는 순간에 보는 훅이 있다(.claude/hooks/require_test_first.py). 층과 테스트 이름의 대응을 고치면 함께 고친다.
 */
class LayerTestPresenceUnitTest {

    @Test
    fun `다섯 층의 클래스마다 정해진 이름의 테스트 클래스가 있다`() {
        // given: main 과 test 의 클래스를 모두 찾고, 그 가운데 다섯 층의 클래스를 고른다
        val classNames = findClassNames()
        val targets = classNames.filter { layerOf(it) != null }
        val innerFacades = findInnerFacades(targets)

        // when: 클래스마다 있어야 할 테스트 가운데 없는 것을 모은다
        val missing = targets.flatMap { target ->
            requiredTests(target, innerFacades)
                .filterNot { it in classNames }
                .map { "${target.simpleName()} 의 테스트 ${it.simpleName()} 이 없다 (${it.packageName()})" }
        }

        // then
        // 찾는 방법이 틀려 아무것도 찾지 못한 채 통과하는 일을 막는다
        assertThat(targets).contains(
            "com.minierp.core.erp.salesorder.service.SalesOrderService",
            "com.minierp.core.mcp.salesorder.tool.SalesOrderTools",
        )
        assertThat(missing).isEmpty()
    }

    private fun requiredTests(target: String, innerFacades: Set<String>): List<String> =
        when (layerOf(target)) {
            Layer.CONTROLLER -> listOf("${target}Test")
            Layer.SERVICE -> listOf("${target}UnitTest")
            Layer.MAPPER -> listOf("${target}Test")
            // 도구는 에이전트의 입구다. 컨트롤러처럼 실제 /mcp 로 부르는 통합 테스트를 둔다
            Layer.TOOLS -> listOf("${target}Test")
            // 아무도 부르지 않는 파사드는 API 가 없는 기능의 입구다. 컨트롤러의 자리를 대신하는 통합 테스트를 함께 둔다
            Layer.FACADE -> if (target in innerFacades) listOf("${target}UnitTest") else listOf("${target}UnitTest", "${target}Test")
            null -> emptyList()
        }

    // 컨트롤러나 다른 파사드가 생성자로 받는 파사드를 모은다. 여기에 없는 파사드를 입구로 본다
    private fun findInnerFacades(targets: List<String>): Set<String> =
        targets.filter { layerOf(it) == Layer.CONTROLLER || layerOf(it) == Layer.FACADE }
            .flatMap { controller -> Class.forName(controller).constructors.flatMap { it.parameterTypes.toList() } }
            .map { it.name }
            .filter { layerOf(it) == Layer.FACADE }
            .toSet()

    // 패키지의 마지막 이름이 층이고 클래스 이름이 그 층의 말로 끝나면 그 층의 클래스다 (salesorder.service.SalesOrderService)
    private fun layerOf(className: String): Layer? =
        Layer.entries.firstOrNull { layer ->
            className.packageName().substringAfterLast('.') == layer.packageName && className.simpleName().endsWith(layer.suffix)
        }

    private fun findClassNames(): Set<String> =
        PathMatchingResourcePatternResolver().getResources("classpath*:$BASE_PATH/**/*.class")
            .map { BASE_PATH + it.url.path.substringAfterLast(BASE_PATH).removeSuffix(".class") }
            .map { it.replace('/', '.') }
            // 클래스 안에 선언한 클래스(@Nested, companion)는 따로 보지 않는다
            .filterNot { '$' in it }
            .toSet()

    private fun String.simpleName(): String = substringAfterLast('.')

    private fun String.packageName(): String = substringBeforeLast('.')

    private enum class Layer(val packageName: String, val suffix: String) {
        CONTROLLER("controller", "Controller"),
        FACADE("facade", "Facade"),
        SERVICE("service", "Service"),
        MAPPER("mapper", "Mapper"),
        TOOLS("tool", "Tools"),
    }

    companion object {
        private const val BASE_PATH = "com/minierp/core"
    }
}
