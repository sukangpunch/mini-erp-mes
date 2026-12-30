package com.minierp.core.document.policy

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.WORK_STANDARD
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import com.minierp.core.document.dto.internal.DocumentSearchResultDto
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

/**
 * 같은 틀의 같은 절을 접는 계산이 어떤 후보에서도 지켜야 하는 규칙을 무작위 입력으로 확인한다(DOC-12). 고른 예는 DocumentSectionFolderUnitTest 에 있다.
 * 실패하면 kotest 가 그 시드를 알려 준다. 시드를 PropTestConfig(seed = …) 에 넣으면 같은 입력이 다시 나온다.
 */
class DocumentSectionFolderPropertyTest {

    @Nested
    @DisplayName("fold - 같은 틀의 같은 절을 접고 limit 개를 돌려준다")
    inner class Fold {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `돌려주는 줄 수는 limit 과 접은 묶음 수 가운데 작은 것이다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then
                assertThat(results).hasSize(minOf(input.limit, input.hits.map { keyOf(it) }.distinct().size))
            }

            @Test
            fun `대표는 묶음에서 가장 가까운 것이고 가까운 순서를 지킨다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                val firstOfEachKey = input.hits.distinctBy { keyOf(it) }

                // then
                assertThat(results.map { it.hit }).isEqualTo(firstOfEachKey.take(input.limit))
            }

            @Test
            fun `접힌 문서는 대표와 종류와 절 이름과 본문이 모두 같고 하나도 빠지거나 늘지 않는다`() = check { input, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then
                results.forEach { result ->
                    val sameKey = input.hits.filter { keyOf(it) == keyOf(result.hit) }
                    assertThat(listOf(result.hit.documentCode) + result.sameSectionIn)
                        .containsExactlyInAnyOrderElementsOf(sameKey.map { it.documentCode })
                }
            }

            @Test
            fun `설비 매뉴얼과 작업표준서가 아니면 접지 않는다`() = check { _, results ->
                // given: 무작위 입력은 inputs 가 만든다. when: check 가 계산한다
                // then
                results.filter { it.hit.documentType !in FOLDED_TYPES }.forEach { assertThat(it.sameSectionIn).isEmpty() }
            }

            @Test
            @OptIn(ExperimentalKotest::class)
            fun `무작위 입력이 결과가 갈리는 경우를 모두 지나간다`() {
                // given: 위의 속성들이 쉬운 입력만 보고 통과하지 않았는지 본다. 같은 입력이 나오게 시드를 고정한다
                val seen = mutableMapOf<String, Int>()

                // when
                runBlocking {
                    checkAll(ITERATIONS, PropTestConfig(seed = COVERAGE_SEED), inputs) { input ->
                        cases(input).forEach { seen.merge(it, 1, Int::plus) }
                    }
                }

                // then: 경우마다 적어도 1% 는 나온다
                assertThat(seen.keys).containsExactlyInAnyOrderElementsOf(CASES)
                assertThat(seen.values).allSatisfy { assertThat(it).isGreaterThanOrEqualTo(ITERATIONS / 100) }
            }
        }
    }

    // 무작위 입력마다 계산하고 속성을 확인한다. 실패하면 kotest 가 입력과 시드를 알려 준다
    private fun check(property: (Input, List<DocumentSearchResultDto>) -> Unit) = runBlocking {
        checkAll(ITERATIONS, inputs) { input -> property(input, DocumentSectionFolder.fold(input.hits, input.limit)) }
        Unit
    }

    // 접는 기준을 테스트가 따로 적는다. 접는 종류가 아니면 줄마다 다른 묶음이다
    private fun keyOf(hit: DocumentSearchHitDto): Any =
        if (hit.documentType in FOLDED_TYPES) Triple(hit.documentType, hit.sectionLabel, hit.content) else hit.documentCode

    // 입력이 어느 경우에 드는지 입력만으로 가른다
    private fun cases(input: Input): List<String> {
        val folded = input.hits.filter { it.documentType in FOLDED_TYPES }
        val keys = input.hits.map { keyOf(it) }
        return buildList {
            if (keys.size != keys.distinct().size) add("접히는 줄이 있음")
            if (folded.groupBy { it.documentType to it.sectionLabel }.values.any { group -> group.map { it.content }.distinct().size > 1 }) {
                add("이름이 같아도 본문이 다름")
            }
            if (input.hits.filter { it.documentType !in FOLDED_TYPES }.groupBy { it.sectionLabel }.values.any { it.size > 1 }) {
                add("접지 않는 종류의 같은 이름")
            }
            if (keys.distinct().size > input.limit) add("limit 에 잘림")
        }
    }

    private data class Input(
        val hits: List<DocumentSearchHitDto>,
        val limit: Int,
    )

    companion object {
        private const val ITERATIONS = 1_000
        private const val COVERAGE_SEED = 20261230L
        private val FOLDED_TYPES = setOf(EQUIPMENT_MANUAL, WORK_STANDARD)
        private val CASES = listOf("접히는 줄이 있음", "이름이 같아도 본문이 다름", "접지 않는 종류의 같은 이름", "limit 에 잘림")
        private val LABELS = listOf("2. 안전", "4. 성형 조건")
        private val CONTENTS = listOf("금형 온도 40℃", "금형 온도 60℃")

        // 이름과 본문의 가짓수를 적게 두어 접히는 것과 이름만 같은 것이 자주 나오게 한다. 거리는 가까운 순서로 늘린다
        private val inputs = arbitrary {
            val count = Arb.int(0..30).bind()
            val hits = List(count) { index ->
                DocumentSearchHitDto(
                    documentCode = "DOC-$index",
                    documentType = Arb.enum<DocumentType>().bind(),
                    title = "DOC-$index",
                    sourceUrl = "https://example.com/DOC-$index",
                    effectiveDate = LocalDate.of(2026, 12, 1),
                    sectionLabel = Arb.element(LABELS).bind(),
                    content = Arb.element(CONTENTS).bind(),
                    distance = BigDecimal(index).movePointLeft(2),
                )
            }
            Input(hits, Arb.int(1..10).bind())
        }
    }
}
