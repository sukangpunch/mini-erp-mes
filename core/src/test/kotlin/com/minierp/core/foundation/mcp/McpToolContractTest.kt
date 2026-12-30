package com.minierp.core.foundation.mcp

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.mcp.fixture.McpCallerFixture
import io.modelcontextprotocol.spec.McpSchema
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.SoftAssertions.assertSoftly
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import tools.jackson.databind.json.JsonMapper
import java.nio.file.Files
import java.nio.file.Path

/**
 * 띄운 서버가 /mcp 로 내놓는 도구 목록을 계약 문서(ontology/contracts.md 2절)의 도구 표와 맞춰 본다.
 * REST 의 api-paths.txt 스냅샷이 하는 일을 MCP 도구에 한다. 표에 있지만 아직 만들지 않은 도구는 넘긴다.
 * 에이전트는 이름과 표시만 보고 도구를 고르므로, 이름이 표와 다르거나 조회 도구가 바꾸는 도구로 보이면 실패한다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpToolContractTest {

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @LocalServerPort
    var port: Int = 0

    @Nested
    @DisplayName("이름")
    inner class Names {

        @Test
        fun `서버가 내놓는 도구는 모두 계약 문서의 도구 표에 같은 이름으로 있다`() {
            // given: 계약 문서의 표를 읽는다. 읽는 방법이 틀려 빈 표로 통과하는 일을 막는다
            val contract = readContractTools()
            assertThat(contract).hasSizeGreaterThanOrEqualTo(MIN_CONTRACT_TOOLS)

            // when
            val served = listServedTools()

            // then
            assertThat(served).isNotEmpty()
            assertThat(served.map { it.name() }).isSubsetOf(contract.keys)
        }
    }

    @Nested
    @DisplayName("표시")
    inner class Hints {

        @Test
        fun `계약에서 조회와 미리보기인 도구는 읽기만 한다고, 변경인 도구는 바꾼다고 표시한다`() {
            // given: 표시를 빼면 MCP 의 기본값은 지우거나 바꿀 수 있는 도구다
            val contract = readContractTools()

            // when
            val served = listServedTools().filter { it.name() in contract }

            // then: 어긋난 도구를 한 번에 모두 알린다
            assertSoftly { softly ->
                served.forEach { tool ->
                    val readOnly = contract.getValue(tool.name()) != CHANGE
                    val hints = tool.annotations()
                    softly.assertThat(hints?.readOnlyHint()).`as`("${tool.name()} 의 readOnlyHint").isEqualTo(readOnly)
                    if (readOnly) {
                        softly.assertThat(hints?.destructiveHint()).`as`("${tool.name()} 의 destructiveHint").isFalse()
                    }
                }
            }
        }
    }

    private fun listServedTools(): List<McpSchema.Tool> =
        McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture).use { it.tools() }

    // 도구 표의 줄: | 번호 | `이름` | 하는 일 | 종류 | 필요한 역할 |
    private fun readContractTools(): Map<String, String> =
        Files.readAllLines(CONTRACTS)
            .mapNotNull { TOOL_ROW.matchEntire(it.trim()) }
            .associate { row ->
                val cells = row.value.trim('|').split('|').map { it.trim() }
                cells[1].trim('`') to cells[3]
            }

    companion object {
        private val CONTRACTS: Path = Path.of("../ontology/contracts.md")
        private val TOOL_ROW = Regex("""^\|\s*\d+\s*\|\s*`[a-z_]+`\s*\|.*\|\s*(조회|미리보기|변경)\s*\|.*\|$""")
        private const val CHANGE = "변경"
        private const val MIN_CONTRACT_TOOLS = 15
    }
}
