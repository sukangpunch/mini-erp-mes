package com.minierp.core.foundation.convention

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readLines

/**
 * import 를 쓰는 규칙(code-convention.md 의 "import")을 소스 파일의 글자로 검사한다. src/main 과 src/test 를 모두 본다.
 */
class ImportRuleUnitTest {

    @Test
    fun `와일드카드로 가져오지 않는다`() {
        // given
        val sources = findSources()

        // when: 별표로 끝나는 import 를 모은다
        val problems = sources.flatMap { (path, lines) ->
            lines.filter { WILDCARD_IMPORT.matches(it) }.map { "${path.name}: $it" }
        }

        // then
        assertThat(sources).isNotEmpty()
        assertThat(problems).isEmpty()
    }

    @Test
    fun `오류 코드는 상수를 직접 가져와 이름만으로 쓴다`() {
        // given: 오류 코드를 정의한 파일은 보지 않는다
        val sources = findSources().filterNot { (path, _) -> path.name.endsWith("ErrorCode.kt") }

        // when: import 가 아닌 줄에서 "클래스.상수"로 쓴 곳을 모은다
        val problems = sources.flatMap { (path, lines) ->
            lines.filterNot { it.startsWith("import ") }
                .mapNotNull { QUALIFIED_ERROR_CODE.find(it)?.value }
                .map { "${path.name}: $it 를 상수 이름만으로 쓴다" }
        }

        // then
        assertThat(problems).isEmpty()
    }

    // 테스트는 core/ 에서 돈다. 소스의 자리를 거기서부터 찾는다
    private fun findSources(): List<Pair<Path, List<String>>> =
        SOURCE_ROOTS.flatMap { root ->
            Files.walk(Path.of(root)).use { paths -> paths.filter { it.extension == "kt" }.toList() }
        }.map { it to it.readLines() }

    companion object {
        private val SOURCE_ROOTS = listOf("src/main/kotlin", "src/test/kotlin")
        private val WILDCARD_IMPORT = Regex("^import .*\\.\\*$")
        private val QUALIFIED_ERROR_CODE = Regex("\\b\\w+ErrorCode\\.[A-Z][A-Z0-9_]*\\b")
    }
}
