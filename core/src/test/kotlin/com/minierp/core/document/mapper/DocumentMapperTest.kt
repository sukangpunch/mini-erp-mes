package com.minierp.core.document.mapper

import com.minierp.core.document.domain.DocumentType
import com.minierp.core.document.domain.DocumentType.DEFECT_GUIDE
import com.minierp.core.document.domain.DocumentType.EQUIPMENT_MANUAL
import com.minierp.core.document.domain.DocumentType.LAW
import com.minierp.core.document.domain.DocumentType.PROCEDURE
import com.minierp.core.document.domain.DocumentType.WORK_STANDARD
import com.minierp.core.document.fixture.DocumentFixture
import com.minierp.core.document.fixture.DocumentFixture.Companion.MODEL
import com.minierp.core.document.fixture.DocumentFixture.Companion.사이
import com.minierp.core.document.fixture.DocumentFixture.Companion.축
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

/** 문서와 조각을 넣고 바꾸고 지우는 SQL, 가까운 조각을 찾는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class DocumentMapperTest {

    @Autowired
    lateinit var documentMapper: DocumentMapper

    @Autowired
    lateinit var documentFixture: DocumentFixture

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("findNextDocumentId, findNextDocumentChunkIds - 번호를 먼저 받는다")
    inner class FindNextIds {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `부를 때마다 더 큰 번호를 받고 조각의 번호는 한 번에 여럿을 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val first = documentMapper.findNextDocumentId()
                val second = documentMapper.findNextDocumentId()
                val chunkIds = documentMapper.findNextDocumentChunkIds(3)

                // then
                assertThat(second).isGreaterThan(first)
                assertThat(chunkIds).hasSize(3).doesNotHaveDuplicates().isSorted()
            }
        }
    }

    @Nested
    @DisplayName("insertDocument, findAll - 문서 카드를 넣고 읽는다")
    inner class Cards {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 카드를 그대로 읽고 지운 번호로 다시 넣을 수 있다`() {
                // given: 바꿔 넣을 때는 카드를 지우고 같은 번호로 다시 넣는다
                val equipmentId = masterFixture.사출기("eq01")
                val document = documentFixture.문서(documentMapper.findNextDocumentId(), "MAN-eq01", EQUIPMENT_MANUAL, equipmentId = equipmentId)
                documentMapper.insertDocument(document)
                documentMapper.deleteDocument(document.documentId)

                // when
                documentMapper.insertDocument(document.copy(contentHash = "b".repeat(64), embeddingModel = "other", title = "새 제목"))

                // then
                assertThat(documentMapper.findAll()).containsExactly(
                    document.copy(contentHash = "b".repeat(64), embeddingModel = "other", title = "새 제목"),
                )
            }
        }
    }

    @Nested
    @DisplayName("insertChunks, deleteChunksByDocumentId, deleteDocument - 조각을 넣고 지운다")
    inner class Chunks {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `여러 조각을 한 번에 넣고 4000바이트가 넘는 본문도 그대로 들어간다`() {
                // given: 한글 1,500자는 4,500바이트다
                val documentId = documentMapper.findNextDocumentId()
                documentMapper.insertDocument(documentFixture.문서(documentId, "LAW-A"))
                val ids = documentMapper.findNextDocumentChunkIds(2)
                val long = "가".repeat(1500)

                // when
                documentMapper.insertChunks(
                    listOf(
                        documentFixture.조각(ids[0], documentId, 1, 축(0), content = long),
                        documentFixture.조각(ids[1], documentId, 2, 축(1)),
                    ),
                )

                // then
                assertThat(documentFixture.조각_수(documentId)).isEqualTo(2)
                assertThat(documentMapper.findNearestChunks(축(0), MODEL, LAW, null, null, null, 1).single().content).isEqualTo(long)
            }

            @Test
            fun `문서의 조각을 지우면 다른 문서의 조각은 남고 조각이 없는 문서를 지울 수 있다`() {
                // given
                val a = documentMapper.findNextDocumentId()
                val b = documentMapper.findNextDocumentId()
                documentMapper.insertDocument(documentFixture.문서(a, "LAW-A"))
                documentMapper.insertDocument(documentFixture.문서(b, "LAW-B"))
                val ids = documentMapper.findNextDocumentChunkIds(2)
                documentMapper.insertChunks(listOf(documentFixture.조각(ids[0], a, 1, 축(0)), documentFixture.조각(ids[1], b, 1, 축(1))))

                // when
                documentMapper.deleteChunksByDocumentId(a)
                documentMapper.deleteDocument(a)

                // then
                assertThat(documentMapper.findAll().map { it.documentCode }).containsExactly("LAW-B")
                assertThat(documentFixture.조각_수(b)).isEqualTo(1)
            }
        }
    }

    @Nested
    @DisplayName("findNearestChunks - 질문과 가까운 조각을 찾는다")
    inner class FindNearestChunks {

        private var eq01 = 0L
        private var moldId = 0L

        // 법령(축 0), 설비 eq01 매뉴얼(축 1), 설비 eq02 매뉴얼(축 1에 가까움), 금형 작업표준서(축 2), 불량 가이드(축 3), 절차(축 4)
        @BeforeEach
        fun setUp() {
            eq01 = masterFixture.사출기("eq01")
            val eq02 = masterFixture.사출기("eq02")
            moldId = masterFixture.금형("M-1", masterFixture.반제품("S-1"))
            masterFixture.불량_유형("SILVER_STREAK")
            insert("LAW-A", LAW, 축(0))
            insert("MAN-eq01", EQUIPMENT_MANUAL, 사이(1, 0, 0.9f), equipmentId = eq01)
            insert("MAN-eq02", EQUIPMENT_MANUAL, 축(1), equipmentId = eq02)
            insert("SOP-M-1", WORK_STANDARD, 축(2), moldId = moldId)
            insert("DG-SILVER_STREAK", DEFECT_GUIDE, 축(3), defectTypeCode = "SILVER_STREAK")
            insert("PRC-4M", PROCEDURE, 축(4))
        }

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `가까운 순서로 limit 만큼 돌려주고 줄마다 출처와 거리를 담는다`() {
                // given: 질문은 축 1 이다. eq02 매뉴얼이 똑같고 eq01 매뉴얼이 그다음이다

                // when
                val hits = documentMapper.findNearestChunks(축(1), MODEL, null, null, null, null, 2)

                // then
                assertThat(hits.map { it.documentCode }).containsExactly("MAN-eq02", "MAN-eq01")
                assertThat(hits[0].distance).isEqualByComparingTo(BigDecimal.ZERO)
                assertThat(hits[1].distance).isGreaterThan(BigDecimal.ZERO).isLessThan(BigDecimal("0.1"))
                assertThat(hits[0].sourceUrl).isEqualTo("https://example.com/MAN-eq02")
                assertThat(hits[0].sectionLabel).isEqualTo("제1조")
                assertThat(hits[0].documentType).isEqualTo(EQUIPMENT_MANUAL)
            }

            @Test
            fun `설비를 주면 다른 설비의 매뉴얼만 빠지고 이름표 없는 문서와 다른 종류의 이름표는 남는다`() {
                // given: 설비 eq01 로 찾는다

                // when
                val hits = documentMapper.findNearestChunks(축(1), MODEL, null, eq01, null, null, 10)

                // then: 종류를 주지 않았으므로 법령은 빠진다 (DOC-13)
                assertThat(hits.map { it.documentCode }).containsExactlyInAnyOrder("MAN-eq01", "SOP-M-1", "DG-SILVER_STREAK", "PRC-4M")
                assertThat(hits.first().documentCode).isEqualTo("MAN-eq01")
            }

            @Test
            fun `종류를 주지 않으면 법령은 가장 가까워도 나오지 않는다 (DOC-13)`() {
                // given: 질문은 축 0 이다. LAW-A 가 똑같다

                // when
                val hits = documentMapper.findNearestChunks(축(0), MODEL, null, null, null, null, 10)

                // then
                assertThat(hits.map { it.documentCode })
                    .containsExactlyInAnyOrder("MAN-eq01", "MAN-eq02", "SOP-M-1", "DG-SILVER_STREAK", "PRC-4M")
            }

            @Test
            fun `종류를 주면 그 종류만 나온다`() {
                // given: 따로 준비할 것이 없다

                // when
                val hits = documentMapper.findNearestChunks(축(1), MODEL, LAW, null, null, null, 10)

                // then
                assertThat(hits.map { it.documentCode }).containsExactly("LAW-A")
            }

            @Test
            fun `금형과 불량 유형도 같은 방식으로 거른다`() {
                // given: 없는 번호의 금형과 다른 불량 유형으로 찾는다

                // when
                val hits = documentMapper.findNearestChunks(축(2), MODEL, null, null, moldId + 1000, "SHORT_SHOT", 10)

                // then
                assertThat(hits.map { it.documentCode }).containsExactlyInAnyOrder("MAN-eq01", "MAN-eq02", "PRC-4M")
            }

            @Test
            fun `넣은 문서가 없으면 빈 목록이다`() {
                // given
                documentFixture.문서를_지운다()

                // when & then
                assertThat(documentMapper.findNearestChunks(축(1), MODEL, null, null, null, null, 5)).isEmpty()
            }

            @Test
            fun `다른 모델로 만든 조각은 찾지 않는다`() {
                // given: eq02 매뉴얼만 옛 모델로 만들어져 있다. 질문과 가장 가깝다
                documentFixture.모델을_바꾼다("MAN-eq02", "old-model")

                // when
                val hits = documentMapper.findNearestChunks(축(1), MODEL, null, null, null, null, 10)

                // then
                assertThat(hits.map { it.documentCode }).doesNotContain("MAN-eq02").contains("MAN-eq01")
            }
        }

        private fun insert(
            code: String,
            type: DocumentType,
            vector: FloatArray,
            equipmentId: Long? = null,
            moldId: Long? = null,
            defectTypeCode: String? = null,
        ) {
            val documentId = documentMapper.findNextDocumentId()
            documentMapper.insertDocument(documentFixture.문서(documentId, code, type, equipmentId, moldId, defectTypeCode))
            documentMapper.insertChunks(listOf(documentFixture.조각(documentMapper.findNextDocumentChunkIds(1).single(), documentId, 1, vector)))
        }
    }
}
