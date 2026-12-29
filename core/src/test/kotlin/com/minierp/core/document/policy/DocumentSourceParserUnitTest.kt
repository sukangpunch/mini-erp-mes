package com.minierp.core.document.policy

import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.dto.internal.DocumentSectionDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.io.File
import java.time.LocalDate

/** 공통 모양의 원문(DOC-01)을 읽고 틀린 곳을 모두 모으는지(DOC-11) 확인한다. */
class DocumentSourceParserUnitTest {

    @Nested
    @DisplayName("parse - 원문 하나를 읽는다")
    inner class Parse {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `앞머리의 값과 절을 읽고 첫 절 앞의 안내와 제목은 버린다`() {
                // given
                val text = manual()

                // when
                val result = DocumentSourceParser.parse(PATH, text)

                // then
                assertThat(result.errors).isEmpty()
                val source = checkNotNull(result.source)
                assertThat(source.documentCode).isEqualTo("MAN-eq01")
                assertThat(source.documentType).isEqualTo(EQUIPMENT_MANUAL)
                assertThat(source.title).isEqualTo("eq01 사출성형기 설비 관리 기준서")
                assertThat(source.effectiveDate).isEqualTo(LocalDate.of(2026, 12, 1))
                assertThat(source.sourceUrl).isEqualTo("https://example.com/MAN-eq01.md")
                assertThat(source.equipmentCode).isEqualTo("eq01")
                assertThat(source.moldCode).isNull()
                assertThat(source.sections).containsExactly(
                    DocumentSectionDto("1. 개요", "350톤 사출기다."),
                    DocumentSectionDto("2. 안전", "안전문을 열면 멈춘다.\n\n비상정지 버튼을 매일 확인한다."),
                )
            }

            @Test
            fun `지문은 원문 전체의 SHA-256 이고 한 글자만 달라도 바뀐다`() {
                // given
                val text = manual()

                // when
                val hash = checkNotNull(DocumentSourceParser.parse(PATH, text).source).contentHash
                val changed = checkNotNull(DocumentSourceParser.parse(PATH, text.replace("350톤", "450톤")).source).contentHash

                // then
                assertThat(hash).hasSize(64).matches("[0-9a-f]+")
                assertThat(changed).isNotEqualTo(hash)
            }

            @Test
            fun `이름표가 없는 법령을 읽는다`() {
                // given
                val text = """
                    ---
                    document_code: LAW-A
                    document_type: LAW
                    title: 시험법
                    effective_date: 2026-12-08
                    source_url: https://example.com/law
                    ---

                    # 시험법

                    ## 제1조(목적)

                    이 법은 시험한다.
                """.trimIndent()

                // when
                val result = DocumentSourceParser.parse("law/LAW-A.md", text)

                // then
                assertThat(result.errors).isEmpty()
                assertThat(result.source?.documentType).isEqualTo(LAW)
                assertThat(result.source?.sections).containsExactly(DocumentSectionDto("제1조(목적)", "이 법은 시험한다."))
            }

            @Test
            fun `저장소의 진짜 원문은 모두 틀린 곳 없이 읽히고 문서 코드가 겹치지 않는다`() {
                // given: core/documents 의 법령 4개와 생성 사내 문서 60개
                val files = File(SOURCE_DIR).walkTopDown().filter { it.isFile && it.extension == "md" }.toList()

                // when
                val results = files.map { DocumentSourceParser.parse(it.path, it.readText()) }

                // then
                assertThat(files).hasSize(REAL_SOURCE_COUNT)
                assertThat(results.flatMap { it.errors }).isEmpty()
                assertThat(results.mapNotNull { it.source?.documentCode }).doesNotHaveDuplicates().hasSize(REAL_SOURCE_COUNT)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `앞머리가 없으면 그것만 알린다`() {
                // given
                val text = "# 제목\n\n## 1. 절\n\n본문"

                // when
                val result = DocumentSourceParser.parse(PATH, text)

                // then
                assertThat(result.source).isNull()
                assertThat(result.errors).containsExactly("$PATH: 앞머리(--- 사이)가 없습니다")
            }

            @Test
            fun `빠진 칸과 틀린 값과 종류에 맞지 않는 이름표와 빈 본문을 모두 모은다`() {
                // given: 제목이 없고, 시행일의 모양이 틀리고, 설비 매뉴얼인데 금형이 붙었고, 절이 없다
                val text = """
                    ---
                    document_code: MAN-eq01
                    document_type: EQUIPMENT_MANUAL
                    effective_date: 2026/12/01
                    source_url: https://example.com/MAN-eq01.md
                    mold_code: M-1
                    ---

                    # 제목만 있다
                """.trimIndent()

                // when
                val result = DocumentSourceParser.parse(PATH, text)

                // then
                assertThat(result.source).isNull()
                assertThat(result.errors).containsExactly(
                    "$PATH: title 이 없습니다",
                    "$PATH: effective_date 는 2026-12-01 모양이어야 합니다: 2026/12/01",
                    "$PATH: EQUIPMENT_MANUAL 에는 equipment_code 만 붙습니다: mold_code",
                    "$PATH: EQUIPMENT_MANUAL 에는 equipment_code 가 있어야 합니다",
                    "$PATH: ## 절이 없습니다",
                )
            }

            @Test
            fun `칸에 들어가지 않는 긴 값을 DB 에 닿기 전에 모두 알린다`() {
                // given: 문서 코드 101자, 제목 201자, 주소 501자, 절 이름 191자(나뉘면 "(1/2)" 가 붙을 자리를 남긴다)
                val text = manual()
                    .replace("document_code: MAN-eq01", "document_code: ${"C".repeat(101)}")
                    .replace("title: eq01 사출성형기 설비 관리 기준서", "title: ${"제".repeat(201)}")
                    .replace("source_url: https://example.com/MAN-eq01.md", "source_url: https://${"u".repeat(493)}")
                    .replace("## 1. 개요", "## ${"절".repeat(191)}")

                // when
                val result = DocumentSourceParser.parse(PATH, text)

                // then
                assertThat(result.source).isNull()
                assertThat(result.errors).containsExactly(
                    "$PATH: document_code 의 길이는 100자를 넘을 수 없습니다",
                    "$PATH: title 의 길이는 200자를 넘을 수 없습니다",
                    "$PATH: source_url 의 길이는 500자를 넘을 수 없습니다",
                    "$PATH: ## 절 이름은 190자를 넘을 수 없습니다: ${"절".repeat(20)}…",
                )
            }

            @Test
            fun `모르는 종류를 알린다`() {
                // given
                val text = manual().replace("document_type: EQUIPMENT_MANUAL", "document_type: MEMO")

                // when
                val result = DocumentSourceParser.parse(PATH, text)

                // then
                assertThat(result.errors).containsExactly(
                    "$PATH: document_type 은 LAW, EQUIPMENT_MANUAL, WORK_STANDARD, DEFECT_GUIDE, PROCEDURE 가운데 하나여야 합니다: MEMO",
                )
            }
        }
    }

    private fun manual() = """
        ---
        document_code: MAN-eq01
        document_type: EQUIPMENT_MANUAL
        title: eq01 사출성형기 설비 관리 기준서
        effective_date: 2026-12-01
        equipment_code: eq01
        source_url: https://example.com/MAN-eq01.md
        ---

        > 생성 문서입니다.

        # eq01 사출성형기 설비 관리 기준서

        ## 1. 개요

        350톤 사출기다.

        ## 2. 안전

        안전문을 열면 멈춘다.

        비상정지 버튼을 매일 확인한다.
    """.trimIndent()

    companion object {
        private const val PATH = "equipment-manual/MAN-eq01.md"

        // 테스트는 core 폴더에서 돈다
        private const val SOURCE_DIR = "documents"
        private const val REAL_SOURCE_COUNT = 64
    }
}
