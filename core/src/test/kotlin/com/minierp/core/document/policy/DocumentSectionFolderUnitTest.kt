package com.minierp.core.document.policy

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.domain.DocumentType.DEFECT_GUIDE
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.domain.DocumentType.PROCEDURE
import com.minierp.core.document.domain.DocumentType.WORK_STANDARD
import com.minierp.core.document.dto.internal.DocumentSearchHitDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

/** 같은 틀로 찍어 낸 문서의 같은 절을 하나로 접는 계산(DOC-12). */
class DocumentSectionFolderUnitTest {

    @Nested
    @DisplayName("fold - 같은 틀의 같은 절을 접고 limit 개를 돌려준다")
    inner class Fold {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `같은 종류의 같은 절 이름과 본문은 가장 가까운 것이 대표가 되고 나머지는 sameSectionIn 에 든다`() {
                // given: 가까운 순서로 온 후보
                val hits = listOf(
                    hit("MAN-eq02", EQUIPMENT_MANUAL, "3. 일상 점검", "0.1"),
                    hit("MAN-eq03", EQUIPMENT_MANUAL, "3. 일상 점검", "0.2"),
                    hit("DG-BURR", DEFECT_GUIDE, "1. 정의", "0.3"),
                    hit("MAN-eq06", EQUIPMENT_MANUAL, "3. 일상 점검", "0.4"),
                    hit("MAN-eq02", EQUIPMENT_MANUAL, "5. 정지 사유와 조치", "0.5"),
                )

                // when
                val results = DocumentSectionFolder.fold(hits, 5)

                // then
                assertThat(results.map { it.hit.documentCode to it.hit.sectionLabel }).containsExactly(
                    "MAN-eq02" to "3. 일상 점검",
                    "DG-BURR" to "1. 정의",
                    "MAN-eq02" to "5. 정지 사유와 조치",
                )
                assertThat(results.map { it.sameSectionIn }).containsExactly(listOf("MAN-eq03", "MAN-eq06"), emptyList(), emptyList())
            }

            @Test
            fun `절 이름이 같아도 본문이 다르면 접지 않는다`() {
                // given: 금형마다 성형 조건이 다르고, 사출기와 조립기의 점검 항목이 다르다
                val hits = listOf(
                    hit("SOP-M-BM1-LH", WORK_STANDARD, "4. 성형 조건", "0.1", "금형 온도 40℃"),
                    hit("SOP-M-SM1-LH", WORK_STANDARD, "4. 성형 조건", "0.2", "금형 온도 60℃"),
                    hit("SOP-M-SM1-RH", WORK_STANDARD, "4. 성형 조건", "0.3", "금형 온도 60℃"),
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "3. 일상 점검", "0.4", "작동유 온도"),
                    hit("MAN-as01", EQUIPMENT_MANUAL, "3. 일상 점검", "0.5", "공압 0.5~0.6MPa"),
                )

                // when
                val results = DocumentSectionFolder.fold(hits, 5)

                // then
                assertThat(results.map { it.hit.documentCode }).containsExactly("SOP-M-BM1-LH", "SOP-M-SM1-LH", "MAN-eq01", "MAN-as01")
                assertThat(results.map { it.sameSectionIn }).containsExactly(emptyList(), listOf("SOP-M-SM1-RH"), emptyList(), emptyList())
            }

            @Test
            fun `작업표준서도 같은 절 이름이면 접지만 설비 매뉴얼과는 접지 않는다`() {
                // given
                val hits = listOf(
                    hit("SOP-M-SM1-LH", WORK_STANDARD, "8. 안전", "0.1"),
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "8. 안전", "0.2"),
                    hit("SOP-M-SM1-RH", WORK_STANDARD, "8. 안전", "0.3"),
                )

                // when
                val results = DocumentSectionFolder.fold(hits, 5)

                // then
                assertThat(results.map { it.hit.documentCode }).containsExactly("SOP-M-SM1-LH", "MAN-eq01")
                assertThat(results.first().sameSectionIn).containsExactly("SOP-M-SM1-RH")
            }

            @Test
            fun `불량 가이드와 사내 절차와 법령은 절 이름이 같아도 접지 않는다`() {
                // given
                val hits = listOf(
                    hit("DG-BURR", DEFECT_GUIDE, "1. 정의", "0.1"),
                    hit("DG-SINK_MARK", DEFECT_GUIDE, "1. 정의", "0.2"),
                    hit("PRC-A", PROCEDURE, "1. 목적", "0.3"),
                    hit("PRC-B", PROCEDURE, "1. 목적", "0.4"),
                    hit("LAW-A", LAW, "제1조(목적)", "0.5"),
                    hit("LAW-B", LAW, "제1조(목적)", "0.6"),
                )

                // when
                val results = DocumentSectionFolder.fold(hits, 10)

                // then
                assertThat(results).hasSize(6).allSatisfy { assertThat(it.sameSectionIn).isEmpty() }
            }

            @Test
            fun `나뉜 절은 나눔 표시까지 같은 것끼리만 접는다`() {
                // given: 한 문서의 앞뒤 조각은 서로 접히지 않는다
                val hits = listOf(
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "5. 정지 사유와 조치 (1/2)", "0.1"),
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "5. 정지 사유와 조치 (2/2)", "0.2"),
                    hit("MAN-eq02", EQUIPMENT_MANUAL, "5. 정지 사유와 조치 (1/2)", "0.3"),
                )

                // when
                val results = DocumentSectionFolder.fold(hits, 5)

                // then
                assertThat(results.map { it.hit.sectionLabel }).containsExactly("5. 정지 사유와 조치 (1/2)", "5. 정지 사유와 조치 (2/2)")
                assertThat(results.map { it.sameSectionIn }).containsExactly(listOf("MAN-eq02"), emptyList())
            }

            @Test
            fun `접은 뒤 limit 개만 돌려주고 limit 뒤의 후보도 앞의 대표에 접힌다`() {
                // given
                val hits = listOf(
                    hit("MAN-eq01", EQUIPMENT_MANUAL, "2. 안전", "0.1"),
                    hit("DG-BURR", DEFECT_GUIDE, "1. 정의", "0.2"),
                    hit("DG-BURR", DEFECT_GUIDE, "2. 판정 조건", "0.3"),
                    hit("MAN-eq02", EQUIPMENT_MANUAL, "2. 안전", "0.4"),
                )

                // when
                val results = DocumentSectionFolder.fold(hits, 2)

                // then
                assertThat(results.map { it.hit.sectionLabel }).containsExactly("2. 안전", "1. 정의")
                assertThat(results.first().sameSectionIn).containsExactly("MAN-eq02")
            }

            @Test
            fun `후보가 없으면 빈 목록이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(DocumentSectionFolder.fold(emptyList(), 5)).isEmpty()
            }
        }
    }

    private fun hit(
        documentCode: String,
        documentType: DocumentType,
        sectionLabel: String,
        distance: String,
        content: String = "본문",
    ) = DocumentSearchHitDto(
        documentCode = documentCode,
        documentType = documentType,
        title = documentCode,
        sourceUrl = "https://example.com/$documentCode",
        effectiveDate = LocalDate.of(2026, 12, 1),
        sectionLabel = sectionLabel,
        content = content,
        distance = BigDecimal(distance),
    )
}
