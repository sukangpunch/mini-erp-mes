package com.minierp.core.mcp.document.tool

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.document.dto.internal.DocumentSourceInputDto
import com.minierp.core.document.facade.DocumentSyncFacade
import com.minierp.core.document.fixture.DocumentFixture
import com.minierp.core.document.fixture.DocumentSamples
import com.minierp.core.foundation.support.FakeEmbeddingClient
import com.minierp.core.foundation.support.FakeEmbeddingConfiguration
import com.minierp.core.foundation.support.FixedClockConfiguration
import com.minierp.core.foundation.support.McpTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.fixture.McpCallerFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import tools.jackson.databind.json.JsonMapper

/**
 * MCP 클라이언트로 실제 포트의 /mcp 에 붙어 문서 검색 도구를 부른다. 시나리오는 docs/domain/scenarios/document-search.md 다.
 * 임베딩은 같은 낱말이 많을수록 가까운 가짜로 바꾼다. 서버는 다른 트랜잭션에서 읽으므로 넣은 문서를 실제로 커밋하고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class, FixedClockConfiguration::class, FakeEmbeddingConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DocumentToolsTest {

    @Autowired
    lateinit var documentSyncFacade: DocumentSyncFacade

    @Autowired
    lateinit var embeddingClient: FakeEmbeddingClient

    @Autowired
    lateinit var documentFixture: DocumentFixture

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @LocalServerPort
    var port: Int = 0

    private lateinit var client: McpTestClient

    @BeforeEach
    fun `시나리오의 문서 다섯을 넣고 클라이언트를 붙인다`() {
        embeddingClient.reset()
        masterFixture.사출기("eq01")
        masterFixture.사출기("eq02")
        masterFixture.불량_유형("SILVER_STREAK")
        documentSyncFacade.sync(DocumentSamples.ALL.map { (path, content) -> DocumentSourceInputDto(path, content) })
        client = McpTestClient(port, jsonMapper, accessTokenIssuer, mcpCallerFixture)
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        client.close()
        embeddingClient.reset()
        documentFixture.문서를_지운다()
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("search_documents - 질문과 가까운 문서 조각을 찾는다")
    inner class SearchDocuments {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `읽기만 하는 도구로 목록에 있다`() {
                // given: 따로 준비할 것이 없다

                // when
                val tool = client.tool("search_documents")

                // then
                assertThat(tool.annotations().readOnlyHint()).isTrue()
                assertThat(tool.inputSchema()["required"] as List<*>).containsExactly("query")
            }

            @Test
            fun `가까운 순서로 조각과 출처와 거리를 돌려준다 (DOC-06, DOC-07)`() {
                // given: 문서 다섯은 @BeforeEach 에서 넣는다

                // when
                val result = client.call("search_documents", mapOf("query" to "방호장치", "documentType" to "LAW"))

                // then: LAW-A 의 조 두 개
                assertThat(result.isError()).isNotEqualTo(true)
                val hits = client.bodyOf(result)["results"].toList()
                assertThat(hits).hasSize(2)
                val first = hits.first()
                assertThat(first["documentCode"].asString()).isEqualTo("LAW-A")
                assertThat(first["sectionLabel"].asString()).isEqualTo("제2조(방호장치)")
                assertThat(first["sourceUrl"].asString()).isEqualTo("https://example.com/LAW-A")
                assertThat(first["effectiveDate"].asString()).isEqualTo("2026-12-01")
                assertThat(hits.map { it["distance"].decimalValue() }).isSorted()
            }

            @Test
            fun `설비를 주면 다른 설비의 매뉴얼만 빼고 이름표 없는 문서는 함께 찾는다 (DOC-07)`() {
                // given: 문서 다섯은 @BeforeEach 에서 넣는다

                // when
                val result = client.call("search_documents", mapOf("query" to "안전문", "equipmentCode" to "eq01", "limit" to 10))

                // then
                val codes = client.bodyOf(result)["results"].toList().map { it["documentCode"].asString() }.toSet()
                assertThat(codes).contains("MAN-eq01", "PRC-4M").doesNotContain("MAN-eq02", "LAW-A")
            }

            @Test
            fun `현장 말이 있으면 덧붙인 문서 말을 expandedTerms 로 알려 준다 (DOC-15)`() {
                // given: core 의 용어집에서 히케는 싱크마크이고, 2호기는 eq02 로 바꾼다

                // when
                val result = client.call("search_documents", mapOf("query" to "2호기 히케 나면 뭐부터 봐?"))

                // then
                val body = client.bodyOf(result)
                assertThat(body["query"].asString()).isEqualTo("2호기 히케 나면 뭐부터 봐?")
                assertThat(body["expandedTerms"].toList().map { it.asString() }).containsExactly("싱크마크", "eq02")
            }

            @Test
            fun `다른 낱말 속에 든 현장 말은 넓히지 않는다 (DOC-15)`() {
                // given: "동바리"의 "바리", "8쇼트"의 "쇼트"는 현장 말이 아니다

                // when
                val result = client.call("search_documents", mapOf("query" to "동바리를 세울 때 8쇼트마다 봐야 하나"))

                // then
                assertThat(client.bodyOf(result)["expandedTerms"].toList()).isEmpty()
            }

            @Test
            fun `종류를 주지 않으면 법령은 찾지 않는다 (DOC-13)`() {
                // given: 문서 다섯은 @BeforeEach 에서 넣는다. LAW-A 에 "제2조(방호장치)"가 있다

                // when
                val result = client.call("search_documents", mapOf("query" to "방호장치", "limit" to 10))

                // then
                val codes = client.bodyOf(result)["results"].toList().map { it["documentCode"].asString() }
                assertThat(codes).isNotEmpty().doesNotContain("LAW-A")
            }

            @Test
            fun `종류를 주면 그 종류의 문서만 찾는다 (DOC-07)`() {
                // given: 문서 다섯은 @BeforeEach 에서 넣는다

                // when
                val result = client.call("search_documents", mapOf("query" to "안전", "documentType" to "LAW", "limit" to 10))

                // then
                val codes = client.bodyOf(result)["results"].toList().map { it["documentCode"].asString() }
                assertThat(codes).isNotEmpty().containsOnly("LAW-A")
            }

            @Test
            fun `같은 틀의 같은 절은 본문까지 같을 때만 하나로 접고 접힌 문서를 sameSectionIn 에 담는다 (DOC-12)`() {
                // given: 문서 다섯은 @BeforeEach 에서 넣는다. MAN-eq01 과 MAN-eq02 의 "2. 안전"은 본문이 같고 "1. 개요"는 설비 이름이 달라 본문이 다르다

                // when
                val result = client.call("search_documents", mapOf("query" to "안전", "limit" to 10))

                // then
                val hits = client.bodyOf(result)["results"].toList()
                val safety = hits.filter { it["sectionLabel"].asString() == "2. 안전" }
                assertThat(safety).hasSize(1)
                val folded = safety.single()["sameSectionIn"].toList().map { it.asString() }
                assertThat(listOf(safety.single()["documentCode"].asString()) + folded).containsExactlyInAnyOrder("MAN-eq01", "MAN-eq02")
                val overview = hits.filter { it["sectionLabel"].asString() == "1. 개요" }
                assertThat(overview.map { it["documentCode"].asString() }).containsExactlyInAnyOrder("MAN-eq01", "MAN-eq02")
                assertThat(hits.filter { it["sectionLabel"].asString() != "2. 안전" })
                    .allSatisfy { assertThat(it["sameSectionIn"].toList()).isEmpty() }
            }

            @Test
            fun `설비를 주면 접힐 것이 없어 sameSectionIn 이 비어 있다 (DOC-12)`() {
                // given: 문서 다섯은 @BeforeEach 에서 넣는다

                // when
                val result = client.call("search_documents", mapOf("query" to "안전", "equipmentCode" to "eq01", "limit" to 10))

                // then
                val safety = client.bodyOf(result)["results"].toList().single { it["sectionLabel"].asString() == "2. 안전" }
                assertThat(safety["documentCode"].asString()).isEqualTo("MAN-eq01")
                assertThat(safety["sameSectionIn"].toList()).isEmpty()
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 이름표와 범위 밖의 limit 은 오류 결과에 INVALID_REQUEST 와 모든 까닭을 담는다 (DOC-08)`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = client.call("search_documents", mapOf("query" to "안전", "equipmentCode" to "eq99", "limit" to 0))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result))
                    .isEqualTo("INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (limit 은 1 에서 10 사이여야 합니다: 0, 설비 eq99 가 없습니다)")
            }

            @Test
            fun `임베딩 서버가 꺼져 있으면 오류 결과에 EMBEDDING_UNAVAILABLE 을 담는다 (DOC-09)`() {
                // given
                embeddingClient.available = false

                // when
                val result = client.call("search_documents", mapOf("query" to "안전"))

                // then
                assertThat(result.isError()).isTrue()
                assertThat(client.errorOf(result)).startsWith("EMBEDDING_UNAVAILABLE: ")
            }
        }
    }
}
