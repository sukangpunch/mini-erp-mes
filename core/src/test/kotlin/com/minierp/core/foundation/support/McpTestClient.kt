package com.minierp.core.foundation.support

import io.modelcontextprotocol.client.McpClient
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
import io.modelcontextprotocol.spec.McpSchema
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration

/**
 * 에이전트가 쓰는 길 그대로 실제 포트의 /mcp 에 붙는 MCP 클라이언트. 도구의 통합 테스트가 쓴다.
 * 테스트가 끝나면 close 로 끊는다.
 */
class McpTestClient(
    port: Int,
    private val jsonMapper: JsonMapper,
) : AutoCloseable {

    private val client: McpSyncClient = McpClient
        .sync(HttpClientStreamableHttpTransport.builder("http://localhost:$port").endpoint("/mcp").build())
        .requestTimeout(Duration.ofSeconds(10))
        .build()
        .also { it.initialize() }

    fun tool(name: String): McpSchema.Tool = client.listTools().tools().single { it.name() == name }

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
}
