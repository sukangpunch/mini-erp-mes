package com.minierp.core.mcp.document.tool

import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.dto.internal.DocumentSearchAnswerDto
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import com.minierp.core.document.dto.internal.DocumentSearchResultDto
import com.minierp.core.document.exception.DocumentErrorCode.EMBEDDING_UNAVAILABLE
import com.minierp.core.document.service.DocumentService
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.master.service.DefectTypeService
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.MoldService
import com.minierp.core.mcp.support.ToolCallException
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

/** 문서 검색 도구가 입력을 거르고 서비스의 결과를 에이전트에게 줄 모양으로 바꾸는 것을 서비스 없이 확인한다. */
class DocumentToolsUnitTest {

    private val documentService = mockk<DocumentService>()
    private val equipmentService = mockk<EquipmentService>()
    private val moldService = mockk<MoldService>()
    private val defectTypeService = mockk<DefectTypeService>()
    private val documentTools = DocumentTools(documentService, equipmentService, moldService, defectTypeService)

    @Nested
    @DisplayName("searchDocuments - 질문과 가까운 문서 조각을 찾는다")
    inner class SearchDocuments {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `이름표를 번호로 바꿔 넘기고 조각마다 출처와 거리를 담는다 (DOC-06, DOC-07)`() {
                // given
                every { equipmentService.findIdByCode("eq01") } returns 1
                every { moldService.findIdByCode("M-1") } returns 2
                every { defectTypeService.exists("SILVER_STREAK") } returns true
                every { documentService.search("방호장치", LAW, 1, 2, "SILVER_STREAK", 3) } returns
                    DocumentSearchAnswerDto(emptyList(), listOf(DocumentSearchResultDto(hit(), emptyList())))

                // when
                val response = documentTools.searchDocuments("방호장치", "LAW", "eq01", "M-1", "SILVER_STREAK", 3)

                // then
                assertThat(response.query).isEqualTo("방호장치")
                assertThat(response.results.single().sourceUrl).isEqualTo("https://example.com/law")
                assertThat(response.results.single().sectionLabel).isEqualTo("제2조(방호장치)")
                assertThat(response.results.single().distance).isEqualByComparingTo("0.12")
                assertThat(response.results.single().sameSectionIn).isEmpty()
            }

            @Test
            fun `접힌 문서의 코드를 sameSectionIn 에 담는다 (DOC-12)`() {
                // given
                every { documentService.search("안전", null, null, null, null, 5) } returns
                    DocumentSearchAnswerDto(emptyList(), listOf(DocumentSearchResultDto(hit(), listOf("MAN-eq02", "MAN-eq03"))))

                // when
                val response = documentTools.searchDocuments("안전", null, null, null, null, null)

                // then
                assertThat(response.results.single().sameSectionIn).containsExactly("MAN-eq02", "MAN-eq03")
            }

            @Test
            fun `limit 을 주지 않으면 5개를 찾고 넣은 문서가 없으면 빈 목록이다 (DOC-10)`() {
                // given
                every { documentService.search("방호장치", null, null, null, null, 5) } returns DocumentSearchAnswerDto(emptyList(), emptyList())

                // when
                val response = documentTools.searchDocuments("방호장치", null, null, null, null, null)

                // then
                assertThat(response.results).isEmpty()
            }

            @Test
            fun `덧붙인 문서 말을 expandedTerms 에 담는다 (DOC-15)`() {
                // given
                every { documentService.search("히케", null, null, null, null, 5) } returns DocumentSearchAnswerDto(listOf("싱크마크"), emptyList())

                // when
                val response = documentTools.searchDocuments("히케", null, null, null, null, null)

                // then
                assertThat(response.query).isEqualTo("히케")
                assertThat(response.expandedTerms).containsExactly("싱크마크")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `빈 질문과 모르는 종류와 없는 이름표와 범위 밖의 limit 을 모두 모아 알린다 (DOC-08)`() {
                // given
                every { equipmentService.findIdByCode("eq99") } returns null
                every { moldService.findIdByCode("M-9") } returns null
                every { defectTypeService.exists("NONE") } returns false

                // when & then
                assertThatThrownBy { documentTools.searchDocuments(" ", "MEMO", "eq99", "M-9", "NONE", 11) }
                    .isInstanceOfSatisfying(ToolCallException::class.java) {
                        assertThat(it.errorCode).isEqualTo(INVALID_REQUEST)
                        assertThat(it.message).isEqualTo(
                            "INVALID_REQUEST: 요청의 값이 올바르지 않습니다 (query 가 비어 있습니다, " +
                                "documentType 은 LAW, EQUIPMENT_MANUAL, WORK_STANDARD, DEFECT_GUIDE, PROCEDURE 가운데 하나여야 합니다: MEMO, " +
                                "limit 은 1 에서 10 사이여야 합니다: 11, 설비 eq99 가 없습니다, 금형 M-9 가 없습니다, 불량 유형 NONE 이 없습니다)",
                        )
                    }
                verify(exactly = 0) { documentService.search(any(), any(), any(), any(), any(), any()) }
            }

            @Test
            fun `임베딩 서버에 닿지 못하면 그 오류를 도구의 오류로 알린다 (DOC-09)`() {
                // given
                every { documentService.search(any(), any(), any(), any(), any(), any()) } throws BusinessException(EMBEDDING_UNAVAILABLE)

                // when & then
                assertThatThrownBy { documentTools.searchDocuments("방호장치", null, null, null, null, null) }
                    .isInstanceOfSatisfying(ToolCallException::class.java) { assertThat(it.errorCode).isEqualTo(EMBEDDING_UNAVAILABLE) }
            }
        }
    }

    private fun hit() = DocumentSearchHitDto(
        "LAW-A", LAW, "시험 안전법", "https://example.com/law", LocalDate.of(2026, 12, 1), "제2조(방호장치)", "본문", BigDecimal("0.12"),
    )
}
