package com.minierp.core.document.service

import com.minierp.core.document.domain.Document
import com.minierp.core.document.domain.DocumentChunk
import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.dto.internal.DocumentChunkDraftDto
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import com.minierp.core.document.dto.internal.DocumentSearchResultDto
import com.minierp.core.document.dto.internal.DocumentSectionDto
import com.minierp.core.document.dto.internal.DocumentSourceDto
import com.minierp.core.document.dto.internal.DocumentSyncPlanDto
import com.minierp.core.document.dto.internal.DocumentWriteDto
import com.minierp.core.document.exception.DocumentErrorCode.EMBEDDING_UNAVAILABLE
import com.minierp.core.document.infrastructure.EmbeddingClient
import com.minierp.core.document.mapper.DocumentMapper
import com.minierp.core.document.policy.FieldWordExpander
import com.minierp.core.global.exception.BusinessException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

/** 문서 서비스의 로직을 매퍼와 임베딩 서버 없이 확인한다. SQL 은 DocumentMapperTest 가 본다. */
class DocumentServiceUnitTest {

    private val documentMapper = mockk<DocumentMapper>(relaxUnitFun = true)
    private val embeddingClient = mockk<EmbeddingClient>()
    private val documentService = DocumentService(documentMapper, embeddingClient, FieldWordExpander("히케 => 싱크마크"))

    @Nested
    @DisplayName("apply - 바꿀 문서를 한 트랜잭션에서 바꿔 넣는다")
    inner class Apply {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `새 문서는 번호를 받아 넣고 조각에 미리 받은 번호와 좌표를 붙인다`() {
                // given
                every { embeddingClient.model } returns MODEL
                every { documentMapper.findNextDocumentId() } returns 10
                every { documentMapper.findNextDocumentChunkIds(2) } returns listOf(100, 101)
                val inserted = slot<Document>()
                every { documentMapper.insertDocument(capture(inserted)) } just runs
                val chunks = slot<List<DocumentChunk>>()
                every { documentMapper.insertChunks(capture(chunks)) } just runs

                // when
                val count = documentService.apply(DocumentSyncPlanDto(listOf(write(null, equipmentId = 3)), emptyList()))

                // then
                assertThat(count).isEqualTo(2)
                assertThat(inserted.captured).isEqualTo(
                    Document(10, "MAN-eq01", EQUIPMENT_MANUAL, "매뉴얼", "https://example.com", LocalDate.of(2026, 12, 1), 3, null, null, HASH, MODEL),
                )
                assertThat(chunks.captured.map { Triple(it.chunkId, it.documentId, it.chunkNo) })
                    .containsExactly(Triple(100L, 10L, 1L), Triple(101L, 10L, 2L))
                assertThat(chunks.captured.map { it.embedding.toList() }).containsExactly(listOf(1f), listOf(2f))
                assertThat(chunks.captured.map { it.content }).containsExactly("가", "나")
            }

            @Test
            fun `있는 문서는 옛 조각과 카드를 지운 뒤 같은 번호로 다시 넣는다`() {
                // given
                every { embeddingClient.model } returns MODEL
                every { documentMapper.findNextDocumentChunkIds(2) } returns listOf(100, 101)

                // when
                documentService.apply(DocumentSyncPlanDto(listOf(write(existingDocumentId = 5, equipmentId = 3)), emptyList()))

                // then
                verifyOrder {
                    documentMapper.deleteChunksByDocumentId(5)
                    documentMapper.deleteDocument(5)
                    documentMapper.insertDocument(match { it.documentId == 5L && it.contentHash == HASH })
                    documentMapper.insertChunks(any())
                }
                verify(exactly = 0) { documentMapper.findNextDocumentId() }
            }

            @Test
            fun `지울 카드를 모두 지운 뒤에 넣어 이름표를 맞바꿔도 유일 제약에 걸리지 않는다`() {
                // given: 5번과 6번이 설비를 맞바꾼다
                every { embeddingClient.model } returns MODEL
                every { documentMapper.findNextDocumentChunkIds(2) } returns listOf(100, 101)
                val a = write(existingDocumentId = 5, equipmentId = 4)
                val b = write(existingDocumentId = 6, equipmentId = 3)

                // when
                documentService.apply(DocumentSyncPlanDto(listOf(a, b), emptyList()))

                // then
                verifyOrder {
                    documentMapper.deleteDocument(5)
                    documentMapper.deleteDocument(6)
                    documentMapper.insertDocument(match { it.documentId == 5L })
                    documentMapper.insertDocument(match { it.documentId == 6L })
                }
            }

            @Test
            fun `지울 문서는 조각부터 지운다`() {
                // given: 바꿔 넣을 문서가 없다

                // when
                val count = documentService.apply(DocumentSyncPlanDto(emptyList(), listOf(7)))

                // then
                assertThat(count).isZero()
                verifyOrder {
                    documentMapper.deleteChunksByDocumentId(7)
                    documentMapper.deleteDocument(7)
                }
                verify(exactly = 0) { documentMapper.findNextDocumentChunkIds(any()) }
            }

            @Test
            fun `조각이 많으면 100개씩 나눠 넣는다`() {
                // given: 조각 250개
                every { embeddingClient.model } returns MODEL
                every { documentMapper.findNextDocumentId() } returns 10
                every { documentMapper.findNextDocumentChunkIds(250) } returns (1L..250L).toList()
                val drafts = (1L..250L).map { DocumentChunkDraftDto(it, "제${it}조", "본문", "본문") }
                val write = write(null, equipmentId = 3).copy(chunks = drafts, vectors = drafts.map { floatArrayOf(0f) })

                // when
                documentService.apply(DocumentSyncPlanDto(listOf(write), emptyList()))

                // then
                verify(exactly = 1) { documentMapper.insertChunks(match { it.size == 100 && it.first().chunkId == 1L }) }
                verify(exactly = 1) { documentMapper.insertChunks(match { it.size == 100 && it.first().chunkId == 101L }) }
                verify(exactly = 1) { documentMapper.insertChunks(match { it.size == 50 && it.first().chunkId == 201L }) }
            }
        }
    }

    @Nested
    @DisplayName("search - 질문과 가까운 조각을 찾는다")
    inner class Search {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `질문을 좌표로 바꿔 지금 모델과 거르는 조건과 함께 매퍼에 넘긴다`() {
                // given: 다른 모델로 만든 조각은 거리를 잴 수 없으므로 지금 모델의 것만 찾는다
                val vector = floatArrayOf(0.5f)
                every { embeddingClient.model } returns MODEL
                every { embeddingClient.embed(listOf("방호장치")) } returns listOf(vector)
                val hit = hit("LAW-A", LAW, "제1조", "0.1")
                every { documentMapper.findNearestChunks(vector, MODEL, LAW, 3, null, "SILVER_STREAK", CANDIDATES) } returns listOf(hit)

                // when
                val answer = documentService.search("방호장치", LAW, 3, null, "SILVER_STREAK", 5)

                // then: 현장 말이 없으므로 질문을 그대로 임베딩하고 덧붙인 말이 없다 (DOC-15)
                assertThat(answer.results).containsExactly(DocumentSearchResultDto(hit, emptyList()))
                assertThat(answer.expandedTerms).isEmpty()
            }

            @Test
            fun `현장 말이 있으면 문서 말을 괄호로 덧붙여 임베딩하고 덧붙인 말을 함께 돌려준다 (DOC-15)`() {
                // given: 용어집에서 히케는 싱크마크이고, 2호기는 eq02 로 바꾼다
                val vector = floatArrayOf(0.5f)
                every { embeddingClient.model } returns MODEL
                every { embeddingClient.embed(listOf("2호기 히케 나면 뭐부터 봐? (싱크마크 eq02)")) } returns listOf(vector)
                every { documentMapper.findNearestChunks(vector, MODEL, null, null, null, null, CANDIDATES) } returns emptyList()

                // when
                val answer = documentService.search("2호기 히케 나면 뭐부터 봐?", null, null, null, null, 5)

                // then
                assertThat(answer.expandedTerms).containsExactly("싱크마크", "eq02")
                verify(exactly = 1) { embeddingClient.embed(listOf("2호기 히케 나면 뭐부터 봐? (싱크마크 eq02)")) }
            }

            @Test
            fun `후보를 넉넉히 받아 같은 틀의 같은 절을 접은 뒤 limit 개를 돌려준다 (DOC-12)`() {
                // given: 같은 절이 앞을 다 차지해도 접은 뒤의 다른 절이 limit 안에 들어온다
                val vector = floatArrayOf(0.5f)
                every { embeddingClient.model } returns MODEL
                every { embeddingClient.embed(listOf("안전")) } returns listOf(vector)
                val candidates = listOf(
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "2. 안전", "0.1"),
                    hit("MAN-eq02", EQUIPMENT_MANUAL, "2. 안전", "0.2"),
                    hit("LAW-A", LAW, "제2조(방호장치)", "0.3"),
                )
                every { documentMapper.findNearestChunks(vector, MODEL, null, null, null, null, CANDIDATES) } returns candidates

                // when
                val results = documentService.search("안전", null, null, null, null, 2).results

                // then
                assertThat(results.map { it.hit.documentCode }).containsExactly("MAN-eq01", "LAW-A")
                assertThat(results.first().sameSectionIn).containsExactly("MAN-eq02")
            }

            @Test
            fun `후보가 접혀 limit 개를 못 채우면 후보를 더 받아 채운다 (DOC-12)`() {
                // given: 처음 50개가 모두 같은 절로 접히고, 더 받은 후보에 다른 절이 있다
                val vector = floatArrayOf(0.5f)
                every { embeddingClient.model } returns MODEL
                every { embeddingClient.embed(listOf("안전")) } returns listOf(vector)
                val sameSection = (1..CANDIDATES).map { hit("MAN-eq%02d".format(it), EQUIPMENT_MANUAL, "2. 안전", "0.1") }
                every { documentMapper.findNearestChunks(vector, MODEL, null, null, null, null, CANDIDATES) } returns sameSection
                every { documentMapper.findNearestChunks(vector, MODEL, null, null, null, null, CANDIDATES * 4) } returns
                    sameSection + hit("LAW-A", LAW, "제2조(방호장치)", "0.3")

                // when
                val results = documentService.search("안전", null, null, null, null, 2).results

                // then
                assertThat(results.map { it.hit.documentCode }).containsExactly("MAN-eq01", "LAW-A")
                assertThat(results.first().sameSectionIn).hasSize(CANDIDATES - 1)
            }

            @Test
            fun `받은 후보가 요청보다 적으면 더 남은 것이 없으므로 다시 받지 않는다 (DOC-12)`() {
                // given: 접으면 하나뿐이지만 후보도 둘뿐이다
                val vector = floatArrayOf(0.5f)
                every { embeddingClient.model } returns MODEL
                every { embeddingClient.embed(listOf("안전")) } returns listOf(vector)
                every { documentMapper.findNearestChunks(vector, MODEL, null, null, null, null, CANDIDATES) } returns listOf(
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "2. 안전", "0.1"),
                    hit("MAN-eq02", EQUIPMENT_MANUAL, "2. 안전", "0.2"),
                )

                // when
                val results = documentService.search("안전", null, null, null, null, 5).results

                // then
                assertThat(results).hasSize(1)
                verify(exactly = 1) { documentMapper.findNearestChunks(any(), any(), any(), any(), any(), any(), any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `임베딩 서버에 닿지 못하면 그 오류를 그대로 던지고 매퍼를 부르지 않는다`() {
                // given
                every { embeddingClient.embed(any()) } throws BusinessException(EMBEDDING_UNAVAILABLE)

                // when & then
                assertThatThrownBy { documentService.search("방호장치", null, null, null, null, 5) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(EMBEDDING_UNAVAILABLE) }
                verify(exactly = 0) { documentMapper.findNearestChunks(any(), any(), any(), any(), any(), any(), any()) }
            }
        }
    }

    private fun write(
        existingDocumentId: Long?,
        equipmentId: Long?,
    ) = DocumentWriteDto(
        existingDocumentId = existingDocumentId,
        source = DocumentSourceDto(
            "MAN-eq01", EQUIPMENT_MANUAL, "매뉴얼", "https://example.com", LocalDate.of(2026, 12, 1),
            "eq01", null, null, listOf(DocumentSectionDto("1", "가")), HASH,
        ),
        equipmentId = equipmentId,
        moldId = null,
        chunks = listOf(DocumentChunkDraftDto(1, "1", "가", "매뉴얼 > 1\n가"), DocumentChunkDraftDto(2, "2", "나", "매뉴얼 > 2\n나")),
        vectors = listOf(floatArrayOf(1f), floatArrayOf(2f)),
    )

    private fun hit(
        documentCode: String,
        documentType: DocumentType,
        sectionLabel: String,
        distance: String,
    ) = DocumentSearchHitDto(documentCode, documentType, documentCode, "https://example.com", LocalDate.of(2026, 12, 1), sectionLabel, "본문", BigDecimal(distance))

    companion object {
        private const val MODEL = "bge-m3"
        private const val CANDIDATES = 50
        private val HASH = "c".repeat(64)
    }
}
