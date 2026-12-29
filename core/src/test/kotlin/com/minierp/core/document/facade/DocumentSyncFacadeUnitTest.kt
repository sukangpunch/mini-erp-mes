package com.minierp.core.document.facade

import com.minierp.core.document.domain.Document
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.dto.internal.DocumentSourceInputDto
import com.minierp.core.document.dto.internal.DocumentSyncPlanDto
import com.minierp.core.document.dto.internal.DocumentSyncResultDto
import com.minierp.core.document.exception.DocumentErrorCode.DOCUMENT_SOURCE_INVALID
import com.minierp.core.document.exception.DocumentErrorCode.EMBEDDING_UNAVAILABLE
import com.minierp.core.document.policy.DocumentSourceParser
import com.minierp.core.document.service.DocumentService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.service.DefectTypeService
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.MoldService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 넣기의 갈래(DOC-02, DOC-03, DOC-05, DOC-11)를 서비스 없이 확인한다. 실제 DB 에서는 DocumentControllerTest 가 본다. */
class DocumentSyncFacadeUnitTest {

    private val documentService = mockk<DocumentService>()
    private val equipmentService = mockk<EquipmentService>()
    private val moldService = mockk<MoldService>()
    private val defectTypeService = mockk<DefectTypeService>()
    private val facade = DocumentSyncFacade(documentService, equipmentService, moldService, defectTypeService)

    private val plan = slot<DocumentSyncPlanDto>()

    @BeforeEach
    fun setUp() {
        every { documentService.embeddingModel() } returns MODEL
        every { documentService.embed(any()) } answers { firstArg<List<String>>().map { floatArrayOf(it.length.toFloat()) } }
        every { documentService.apply(capture(plan)) } answers { plan.captured.writes.sumOf { it.chunks.size } }
        every { equipmentService.findIdByCode("eq01") } returns 1
        every { equipmentService.findIdByCode("eq99") } returns null
    }

    @Nested
    @DisplayName("sync - 보낸 원문으로 DB 의 문서를 맞춘다")
    inner class Sync {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `DB 에 없는 문서는 새로 넣고 조각마다 좌표를 붙인다`() {
                // given
                every { documentService.findAll() } returns emptyList()

                // when
                val result = facade.sync(listOf(law(), manual()))

                // then
                assertThat(result).isEqualTo(DocumentSyncResultDto(created = 2, replaced = 0, unchanged = 0, deleted = 0, chunkCount = 3))
                assertThat(plan.captured.writes.map { it.existingDocumentId }).containsOnlyNulls()
                assertThat(plan.captured.writes.first { it.source.documentCode == "MAN-eq01" }.equipmentId).isEqualTo(1)
                assertThat(plan.captured.writes.all { it.vectors.size == it.chunks.size }).isTrue()
            }

            @Test
            fun `지문과 모델이 같은 문서는 그대로 두고 임베딩 서버를 부르지 않는다`() {
                // given
                val law = law()
                every { documentService.findAll() } returns listOf(card(1, "LAW-A", hashOf(law)))

                // when
                val result = facade.sync(listOf(law))

                // then
                assertThat(result).isEqualTo(DocumentSyncResultDto(created = 0, replaced = 0, unchanged = 1, deleted = 0, chunkCount = 0))
                verify(exactly = 0) { documentService.embed(any()) }
            }

            @Test
            fun `지문이 다르거나 모델이 다르면 바꿔 넣고 보내지 않은 문서는 지운다`() {
                // given: LAW-A 는 모델이 다르고, MAN-eq01 은 지문이 다르고, PRC-OLD 는 보내지 않았다
                val law = law()
                every { documentService.findAll() } returns listOf(
                    card(1, "LAW-A", hashOf(law), model = "old-model"),
                    card(2, "MAN-eq01", "0".repeat(64)),
                    card(3, "PRC-OLD", "1".repeat(64)),
                )

                // when
                val result = facade.sync(listOf(law, manual()))

                // then
                assertThat(result).isEqualTo(DocumentSyncResultDto(created = 0, replaced = 2, unchanged = 0, deleted = 1, chunkCount = 3))
                assertThat(plan.captured.writes.map { it.existingDocumentId }).containsExactlyInAnyOrder(1L, 2L)
                assertThat(plan.captured.deleteDocumentIds).containsExactly(3L)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `틀린 원문이 하나라도 있으면 틀린 곳을 모두 알리고 아무것도 바꾸지 않는다`() {
                // given: 없는 설비의 매뉴얼, 앞머리 없는 원문, 같은 코드의 법령 둘
                every { documentService.findAll() } returns emptyList()
                val missingEquipment = manual(code = "MAN-eq99", equipment = "eq99", path = "m/MAN-eq99.md")
                val noFront = DocumentSourceInputDto("x/NO-FRONT.md", "# 제목\n\n## 1\n\n본문")
                val duplicate = law(path = "law/LAW-A-copy.md")

                // when & then
                assertThatThrownBy { facade.sync(listOf(law(), missingEquipment, noFront, duplicate)) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(DOCUMENT_SOURCE_INVALID)
                        assertThat(it.details).containsExactly(
                            "x/NO-FRONT.md: 앞머리(--- 사이)가 없습니다",
                            "law/LAW-A-copy.md: document_code LAW-A 가 law/LAW-A.md 와 겹칩니다",
                            "m/MAN-eq99.md: 설비 eq99 가 없습니다",
                        )
                    }
                verify(exactly = 0) { documentService.apply(any()) }
                verify(exactly = 0) { documentService.embed(any()) }
            }

            @Test
            fun `한 설비의 매뉴얼이 둘이면 알린다`() {
                // given
                every { documentService.findAll() } returns emptyList()

                // when & then
                assertThatThrownBy { facade.sync(listOf(manual(), manual(code = "MAN-eq01-b", path = "m/MAN-eq01-b.md"))) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(DOCUMENT_SOURCE_INVALID)
                        assertThat(it.details).containsExactly("m/MAN-eq01-b.md: 설비 eq01 의 문서가 m/MAN-eq01.md 에도 있습니다")
                    }
            }

            @Test
            fun `임베딩 서버에 닿지 못하면 그 오류를 그대로 던지고 DB 를 바꾸지 않는다`() {
                // given
                every { documentService.findAll() } returns emptyList()
                every { documentService.embed(any()) } throws BusinessException(EMBEDDING_UNAVAILABLE)

                // when & then
                assertThatThrownBy { facade.sync(listOf(law())) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(EMBEDDING_UNAVAILABLE) }
                verify(exactly = 0) { documentService.apply(any()) }
            }

            @Test
            fun `보낸 원문이 없으면 모두 지우지 않고 알린다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThatThrownBy { facade.sync(emptyList()) }
                    .isInstanceOfSatisfying(BusinessException::class.java) {
                        assertThat(it.errorCode).isEqualTo(DOCUMENT_SOURCE_INVALID)
                        assertThat(it.details).containsExactly("보낸 원문이 없습니다")
                    }
            }
        }
    }

    private fun law(path: String = "law/LAW-A.md") = DocumentSourceInputDto(
        path,
        """
        ---
        document_code: LAW-A
        document_type: LAW
        title: 시험법
        effective_date: 2026-12-08
        source_url: https://example.com/law
        ---

        ## 제1조(목적)

        이 법은 시험한다.
        """.trimIndent(),
    )

    private fun manual(
        code: String = "MAN-eq01",
        equipment: String = "eq01",
        path: String = "m/MAN-eq01.md",
    ) = DocumentSourceInputDto(
        path,
        """
        ---
        document_code: $code
        document_type: EQUIPMENT_MANUAL
        title: $equipment 매뉴얼
        effective_date: 2026-12-01
        equipment_code: $equipment
        source_url: https://example.com/$code
        ---

        ## 1. 개요

        사출기다.

        ## 2. 안전

        안전문을 확인한다.
        """.trimIndent(),
    )

    private fun hashOf(input: DocumentSourceInputDto): String =
        checkNotNull(DocumentSourceParser.parse(input.path, input.content).source).contentHash

    private fun card(
        id: Long,
        code: String,
        hash: String,
        model: String = MODEL,
    ) = Document(id, code, if (code.startsWith("MAN")) EQUIPMENT_MANUAL else LAW, code, "https://example.com", LocalDate.of(2026, 12, 1), null, null, null, hash, model)

    companion object {
        private const val MODEL = "bge-m3"
    }
}
