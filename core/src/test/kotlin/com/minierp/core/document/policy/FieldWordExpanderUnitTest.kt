package com.minierp.core.document.policy

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource

/** 현장 말을 문서 말로 넓히는 규칙을 확인한다. 시나리오는 docs/domain/scenarios/document-search.md 의 DOC-15 다. */
class FieldWordExpanderUnitTest {

    private val expander = FieldWordExpander(GLOSSARY)

    @Nested
    @DisplayName("expand - 질문 속 현장 말의 문서 말을 모은다")
    inner class Expand {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `현장 말이 있으면 용어집의 문서 말을 용어집 순서로 모으고 N호기는 설비 코드로 바꿔 뒤에 붙인다`() {
                // given: 용어집은 companion 의 GLOSSARY 다

                // when
                val terms = expander.expand("2호기 가다 바꾸고 히케 나면 뭐부터 봐?")

                // then
                assertThat(terms).containsExactly("싱크마크", "금형", "eq02")
            }

            @Test
            fun `현장 말이 없으면 빈 목록이다`() {
                // given: 용어집은 companion 의 GLOSSARY 다

                // when & then
                assertThat(expander.expand("방호장치")).isEmpty()
            }

            @Test
            fun `한글 현장 말은 바로 앞이 한글이나 숫자면 다른 낱말의 일부로 보고 넓히지 않는다`() {
                // given: 동바리는 거푸집 지지대, 올라가다는 움직임, 8쇼트는 샷 수다

                // when & then
                assertThat(expander.expand("동바리를 세우고 올라가다 8쇼트마다 본다")).isEmpty()
            }

            @Test
            fun `한글 현장 말은 뒤에 조사가 붙어도 맞춘다`() {
                // given: 용어집은 companion 의 GLOSSARY 다

                // when & then
                assertThat(expander.expand("바리가 났어")).containsExactly("버")
            }

            @Test
            fun `영어 현장 말은 대소문자를 가리지 않고 낱말 단위로만 맞춘다`() {
                // given: flashy 는 다른 낱말이다

                // when & then
                assertThat(expander.expand("FLASH 가 났다")).containsExactly("버")
                assertThat(expander.expand("flashy 한 표면")).isEmpty()
            }

            @Test
            fun `질문에 이미 있는 문서 말과 이미 모은 말은 다시 붙이지 않는다`() {
                // given: 바리와 flash 는 같은 문서 말 "버"로 넓혀지고, eq02 는 질문에 있다

                // when & then
                assertThat(expander.expand("eq02 2호기 바리 flash 싱크마크 히케")).containsExactly("버")
            }

            @Test
            fun `N호기의 번호는 두 자리로 맞추고 더 긴 숫자의 꼬리는 바꾸지 않는다`() {
                // given: 123호기는 설비 번호가 아니다

                // when & then
                assertThat(expander.expand("7호기와 12호기와 123호기")).containsExactly("eq07", "eq12")
            }

            @Test
            fun `core 에 들어 있는 용어집 파일을 읽을 수 있다`() {
                // given
                val text = ClassPathResource("document/field-words.txt").getContentAsString(Charsets.UTF_8)

                // when
                val terms = FieldWordExpander(text).expand("2호기 히케 나면 뭐부터 봐?")

                // then
                assertThat(terms).containsExactly("싱크마크", "eq02")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `화살표가 없거나 한쪽이 빈 줄이 있으면 그 줄 번호와 함께 만들기를 거절한다`() {
                // given: 둘째 줄에 화살표가 없고 셋째 줄에 문서 말이 없다
                val text = "가다 => 금형\n히케 싱크마크\n야끼 =>\n"

                // when & then
                assertThatThrownBy { FieldWordExpander(text) }
                    .isInstanceOf(IllegalArgumentException::class.java)
                    .hasMessageContaining("2번째 줄")
                    .hasMessageContaining("3번째 줄")
            }
        }
    }

    companion object {
        private val GLOSSARY = """
            # 주석과 빈 줄은 건너뛴다

            바리, 빠리, flash, burr => 버
            히케, sink => 싱크마크
            가다 => 금형
            쇼트, 숏, short shot => 미성형
        """.trimIndent()
    }
}
