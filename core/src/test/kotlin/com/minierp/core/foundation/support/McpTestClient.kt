package com.minierp.core.foundation.support

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.mcp.fixture.McpCallerFixture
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
 * 에이전트처럼 모든 요청에 사용자를 대신하는 에이전트용 JWT 를 싣는다(AUTH-08). 호출 기록이 사용자를 가리키므로 실제 사용자를 넣어 그 사람으로 부른다(#189).
 * 테스트가 끝나면 close 로 끊고, 그 사람과 호출 기록을 지운다.
 */
class McpTestClient(
    port: Int,
    private val jsonMapper: JsonMapper,
    accessTokenIssuer: AccessTokenIssuer,
    private val mcpCallerFixture: McpCallerFixture,
) : AutoCloseable {

    private val caller = mcpCallerFixture.부르는_사람을_넣는다()

    /** 이 클라이언트로 부르는 사람의 번호. 호출 기록의 user_id 다 */
    val userId: Long = caller.userId

    private val token = accessTokenIssuer.issueForAgent(caller).accessToken

    private val client: McpSyncClient = McpClient
        .sync(
            HttpClientStreamableHttpTransport.builder("http://localhost:$port")
                .endpoint("/mcp")
                .httpRequestCustomizer { builder, _, _, _, _ -> builder.header(AUTHORIZATION, "Bearer $token") }
                .build(),
        )
        .requestTimeout(Duration.ofSeconds(10))
        .build()
        .also {
            // 붙지 못하면 close 가 불리지 않으므로 넣은 사람을 여기서 지운다
            runCatching { it.initialize() }.onFailure { e ->
                mcpCallerFixture.부르는_사람과_호출_기록을_지운다(caller.userId)
                throw e
            }
        }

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
        mcpCallerFixture.부르는_사람과_호출_기록을_지운다(userId)
    }

    private fun textOf(result: McpSchema.CallToolResult): String =
        result.content().filterIsInstance<McpSchema.TextContent>().joinToString("\n") { it.text() }
}
