package com.minierp.core.document.policy

import com.minierp.core.document.dto.internal.DocumentChunkDraftDto
import com.minierp.core.document.dto.internal.DocumentSectionDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 절을 조각으로 나누는 규칙(DOC-04)을 값의 경우마다 확인한다. */
class DocumentChunkerUnitTest {

    @Nested
    @DisplayName("chunk - 절을 조각으로 나눈다")
    inner class Chunk {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `짧은 절은 하나가 조각 하나이고 번호는 문서 안에서 1부터 이어진다`() {
                // given
                val sections = listOf(DocumentSectionDto("1. 개요", "개요다."), DocumentSectionDto("2. 안전", "안전이다."))

                // when
                val chunks = DocumentChunker.chunk(TITLE, sections)

                // then
                assertThat(chunks).containsExactly(
                    DocumentChunkDraftDto(1, "1. 개요", "개요다.", "$TITLE > 1. 개요\n개요다."),
                    DocumentChunkDraftDto(2, "2. 안전", "안전이다.", "$TITLE > 2. 안전\n안전이다."),
                )
            }

            @Test
            fun `1500자 그대로인 절은 나누지 않는다`() {
                // given
                val sections = listOf(DocumentSectionDto("제1조", "가".repeat(1500)))

                // when & then
                assertThat(DocumentChunker.chunk(TITLE, sections)).hasSize(1)
            }

            @Test
            fun `1500자를 넘는 절은 문단 경계에서 나누고 절 이름 뒤에 몇째인지 붙인다`() {
                // given: 800자 문단 셋. 둘을 합치면 1,602자라 넘는다
                val paragraphs = listOf("가".repeat(800), "나".repeat(800), "다".repeat(800))
                val sections = listOf(DocumentSectionDto("제2조(정의)", paragraphs.joinToString("\n\n")))

                // when
                val chunks = DocumentChunker.chunk(TITLE, sections)

                // then
                assertThat(chunks.map { it.sectionLabel }).containsExactly("제2조(정의) (1/3)", "제2조(정의) (2/3)", "제2조(정의) (3/3)")
                assertThat(chunks.map { it.content }).containsExactlyElementsOf(paragraphs)
                assertThat(chunks.map { it.chunkNo }).containsExactly(1L, 2L, 3L)
            }

            @Test
            fun `넘지 않는 만큼은 문단을 함께 묶는다`() {
                // given: 700자 문단 셋. 앞의 둘은 1,402자로 함께 들어간다
                val paragraphs = listOf("가".repeat(700), "나".repeat(700), "다".repeat(700))
                val sections = listOf(DocumentSectionDto("제3조", paragraphs.joinToString("\n\n")))

                // when
                val chunks = DocumentChunker.chunk(TITLE, sections)

                // then
                assertThat(chunks.map { it.content }).containsExactly(paragraphs[0] + "\n\n" + paragraphs[1], paragraphs[2])
            }

            @Test
            fun `빈 줄 없이 긴 법령 조문은 줄 경계에서 나눈다`() {
                // given: 항마다 한 줄. 600자 항 셋
                val lines = listOf("① " + "가".repeat(598), "② " + "나".repeat(598), "③ " + "다".repeat(598))
                val sections = listOf(DocumentSectionDto("제4조", lines.joinToString("\n")))

                // when
                val chunks = DocumentChunker.chunk(TITLE, sections)

                // then
                assertThat(chunks.map { it.content }).containsExactly(lines[0] + "\n" + lines[1], lines[2])
            }

            @Test
            fun `줄 하나가 1500자를 넘으면 그 줄은 자르지 않고 한 조각으로 둔다`() {
                // given
                val sections = listOf(DocumentSectionDto("제5조", "가".repeat(1600) + "\n" + "나".repeat(10)))

                // when
                val chunks = DocumentChunker.chunk(TITLE, sections)

                // then
                assertThat(chunks.map { it.content.length }).containsExactly(1600, 10)
            }
        }
    }

    companion object {
        private const val TITLE = "산업안전보건법"
    }
}
