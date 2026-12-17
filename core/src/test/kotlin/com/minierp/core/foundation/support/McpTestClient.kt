package com.minierp.core.foundation.support

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.support.AccessTokenIssuer
import io.modelcontextprotocol.client.McpClient
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
import io.modelcontextprotocol.spec.McpSchema
import org.springframework.http.HttpHeaders.AUTHORIZATION
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration

/**
 * 에이전트가 쓰는 길 그대로 실제 포트의 /mcp 에 붙는 MCP 클라이언트. 도구의 통합 테스트가 쓴다.
 * 에이전트처럼 모든 요청에 사용자의 JWT 를 싣는다(AUTH-01). 테스트가 끝나면 close 로 끊는다.
 */
class McpTestClient(
    port: Int,
    private val jsonMapper: JsonMapper,
    accessTokenIssuer: AccessTokenIssuer,
) : AutoCloseable {

    private val token = accessTokenIssuer.issue(AppUser(TEST_USER_ID, "mcp-test", "", "MCP 시험")).accessToken

    private val client: McpSyncClient = McpClient
        .sync(
            HttpClientStreamableHttpTransport.builder("http://localhost:$port")
                .endpoint("/mcp")
                .httpRequestCustomizer { builder, _, _, _, _ -> builder.header(AUTHORIZATION, "Bearer $token") }
                .build(),
        )
        .requestTimeout(Duration.ofSeconds(10))
        .build()
        .also { it.initialize() }

    fun tools(): List<McpSchema.Tool> = client.listTools().tools()

    fun tool(name: String): McpSchema.Tool = tools().single { it.name() == name }

    fun call(
        name: String,
        arguments: Map<String, Any> = emptyMap(),
    ): McpSchema.CallToolResult = client.callTool(McpSchema.CallToolRequest.builder(name).arguments(arguments).build())

    /** 오류 결과의 첫 줄. 둘째 줄부터는 Spring AI 가 원인의 메시지를 덧붙인 것이다. */
    fun errorOf(result: McpSchema.CallToolResult): String = textOf(result).lines().first()

    fun bodyOf(result: McpSchema.CallToolResult): JsonNode = jsonMapper.readTree(textOf(result))

    override fun close() {
        client.closeGracefully()
    }

    private fun textOf(result: McpSchema.CallToolResult): String =
        result.content().filterIsInstance<McpSchema.TextContent>().joinToString("\n") { it.text() }

    companion object {
        // 도구는 아직 누가 불렀는지를 DB 에서 찾지 않으므로 없는 번호여도 된다. 감사 로그(#189)를 만들면 다시 본다
        private const val TEST_USER_ID = 1L
    }
}
