package com.minierp.core.document.controller

import com.minierp.core.auth.infrastructure.AccessTokenIssuer
import com.minierp.core.document.fixture.DocumentFixture
import com.minierp.core.document.fixture.DocumentSamples
import com.minierp.core.foundation.support.FakeEmbeddingClient
import com.minierp.core.foundation.support.FakeEmbeddingConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mcp.fixture.McpCallerFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders.AUTHORIZATION
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType.APPLICATION_JSON
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.test.web.servlet.assertj.MvcTestResult
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper

/**
 * 보내기 스크립트가 원문 전부를 보내 문서를 맞춘다(DOC-02, DOC-03, DOC-05, DOC-11). 임베딩은 가짜로 바꾼다.
 * 넣기의 쓰기는 테스트의 트랜잭션에 묻혀 끝나면 되돌아간다. 실패하면 DB 가 그대로인지는 실패 뒤의 상태로 본다.
 */
@Import(TestcontainersConfiguration::class, FakeEmbeddingConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DocumentControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var embeddingClient: FakeEmbeddingClient

    @Autowired
    lateinit var documentFixture: DocumentFixture

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var mcpCallerFixture: McpCallerFixture

    @Autowired
    lateinit var accessTokenIssuer: AccessTokenIssuer

    private lateinit var token: String

    @BeforeEach
    fun `설비 둘과 불량 유형과 사람을 넣는다`() {
        embeddingClient.reset()
        masterFixture.사출기("eq01")
        masterFixture.사출기("eq02")
        masterFixture.불량_유형("SILVER_STREAK")
        token = accessTokenIssuer.issue(mcpCallerFixture.부르는_사람을_넣는다()).accessToken
    }

    @Nested
    @DisplayName("PUT /api/document/documents - 원문 전부로 문서를 맞춘다")
    inner class Sync {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 넣으면 모든 문서와 조각이 들어간다`() {
                // given: DB 에 문서가 없다

                // when
                val result = put(DocumentSamples.ALL)

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().isLenientlyEqualTo("""{"created":5,"replaced":0,"unchanged":0,"deleted":0,"chunkCount":9}""")
                assertThat(documentFixture.문서_코드()).containsExactly("DG-SILVER_STREAK", "LAW-A", "MAN-eq01", "MAN-eq02", "PRC-4M")
                assertThat(documentFixture.절_이름("LAW-A")).containsExactly("제1조(목적)", "제2조(방호장치)")
            }

            @Test
            fun `같은 원문으로 다시 넣으면 아무것도 바뀌지 않는다`() {
                // given
                put(DocumentSamples.ALL)
                val before = documentFixture.조각_번호("MAN-eq01")
                embeddingClient.reset()

                // when
                val result = put(DocumentSamples.ALL)

                // then
                assertThat(result).bodyJson().isLenientlyEqualTo("""{"created":0,"replaced":0,"unchanged":5,"deleted":0,"chunkCount":0}""")
                assertThat(embeddingClient.calls).isZero()
                assertThat(documentFixture.조각_번호("MAN-eq01")).isEqualTo(before)
            }

            @Test
            fun `바뀐 문서만 다시 넣고 사라진 문서는 지운다`() {
                // given: eq01 매뉴얼의 안전 절이 바뀌고 PRC-4M 이 원문에서 빠졌다
                put(DocumentSamples.ALL)
                val eq02Before = documentFixture.조각_번호("MAN-eq02")
                val eq01Before = documentFixture.조각_번호("MAN-eq01")
                val sources = listOf(DocumentSamples.LAW_A, DocumentSamples.MAN_EQ01_CHANGED, DocumentSamples.MAN_EQ02, DocumentSamples.DG_SILVER)

                // when
                val result = put(sources)

                // then
                assertThat(result).bodyJson().isLenientlyEqualTo("""{"created":0,"replaced":1,"unchanged":3,"deleted":1,"chunkCount":2}""")
                assertThat(documentFixture.문서_코드()).doesNotContain("PRC-4M")
                assertThat(documentFixture.조각_번호("MAN-eq02")).isEqualTo(eq02Before)
                assertThat(documentFixture.조각_번호("MAN-eq01")).hasSize(2).doesNotContainAnyElementsOf(eq01Before)
            }

            @Test
            fun `두 문서가 이름표를 맞바꿔도 유일 제약에 걸리지 않고 바뀐다`() {
                // given: MAN-eq01 이 eq02 를, MAN-eq02 가 eq01 을 가리키게 원문을 고쳤다
                put(DocumentSamples.ALL)
                val swapped = DocumentSamples.ALL.map {
                    when (it) {
                        DocumentSamples.MAN_EQ01 -> it.copy(second = it.second.replace("equipment_code: eq01", "equipment_code: eq02"))
                        DocumentSamples.MAN_EQ02 -> it.copy(second = it.second.replace("equipment_code: eq02", "equipment_code: eq01"))
                        else -> it
                    }
                }

                // when
                val result = put(swapped)

                // then
                assertThat(result).hasStatusOk()
                assertThat(result).bodyJson().isLenientlyEqualTo("""{"created":0,"replaced":2,"unchanged":3,"deleted":0}""")
                assertThat(documentFixture.설비_코드("MAN-eq01")).isEqualTo("eq02")
                assertThat(documentFixture.설비_코드("MAN-eq02")).isEqualTo("eq01")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `임베딩 서버가 꺼져 있으면 503 이고 DB 는 그대로다`() {
                // given
                put(DocumentSamples.ALL)
                val before = documentFixture.조각_번호("MAN-eq01")
                embeddingClient.available = false

                // when
                val result = put(DocumentSamples.ALL.filter { it != DocumentSamples.PRC_4M }.map { if (it == DocumentSamples.MAN_EQ01) DocumentSamples.MAN_EQ01_CHANGED else it })

                // then
                assertThat(result).hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("EMBEDDING_UNAVAILABLE")
                assertThat(documentFixture.조각_번호("MAN-eq01")).isEqualTo(before)
                assertThat(documentFixture.문서_코드()).contains("PRC-4M")
            }

            @Test
            fun `틀린 원문이 하나라도 있으면 422 로 모두 알리고 아무것도 바꾸지 않는다`() {
                // given: 없는 설비의 매뉴얼과 앞머리 없는 원문이 섞였다
                put(DocumentSamples.ALL)
                val before = documentFixture.조각_번호("MAN-eq01")
                val missing = "equipment-manual/MAN-eq99.md" to DocumentSamples.MAN_EQ01.second.replace("eq01", "eq99")
                val noFront = "x/NO-FRONT.md" to "# 제목\n\n## 1\n\n본문"

                // when
                val result = put(DocumentSamples.ALL.map { if (it == DocumentSamples.MAN_EQ01) DocumentSamples.MAN_EQ01_CHANGED else it } + missing + noFront)

                // then
                assertThat(result).hasStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("DOCUMENT_SOURCE_INVALID")
                assertThat(result).bodyJson().extractingPath("$.details").isEqualTo(
                    listOf("x/NO-FRONT.md: 앞머리(--- 사이)가 없습니다", "equipment-manual/MAN-eq99.md: 설비 eq99 가 없습니다"),
                )
                assertThat(documentFixture.조각_번호("MAN-eq01")).isEqualTo(before)
            }

            @Test
            fun `빈 목록은 400 이다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = put(emptyList())

                // then
                assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
            }

            @Test
            fun `JWT 없이 부르면 401 이고 에이전트용 JWT 로 부르면 403 이다`() {
                // given
                val agentToken = accessTokenIssuer.issueForAgent(mcpCallerFixture.부르는_사람을_넣는다()).accessToken
                val body = bodyOf(DocumentSamples.ALL)

                // when
                val anonymous = mvc.put().uri(PATH).contentType(APPLICATION_JSON).content(body).exchange()
                val agent = mvc.put().uri(PATH).contentType(APPLICATION_JSON).content(body).header(AUTHORIZATION, "Bearer $agentToken").exchange()

                // then
                assertThat(anonymous).hasStatus(HttpStatus.UNAUTHORIZED)
                assertThat(agent).hasStatus(HttpStatus.FORBIDDEN)
                assertThat(documentFixture.문서_코드()).isEmpty()
            }
        }
    }

    private fun put(sources: List<Pair<String, String>>): MvcTestResult =
        mvc.put().uri(PATH).contentType(APPLICATION_JSON).content(bodyOf(sources)).header(AUTHORIZATION, "Bearer $token").exchange()

    private fun bodyOf(sources: List<Pair<String, String>>): String =
        jsonMapper.writeValueAsString(mapOf("documents" to sources.map { (path, content) -> mapOf("path" to path, "content" to content) }))

    companion object {
        private const val PATH = "/api/document/documents"
    }
}
