package com.minierp.core.mes.material.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.material.domain.MaterialCharge
import com.minierp.core.mes.material.fixture.MaterialFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDateTime

/** 자재 투입을 넣고 설비와 순번으로 찾는 SQL 을 실제 Oracle 에서 확인한다. 설비 둘(eq03, eq04)이 섞이지 않는지도 본다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class MaterialChargeMapperTest {

    @Autowired
    lateinit var materialChargeMapper: MaterialChargeMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var materialFixture: MaterialFixture

    private var eq03: Long = 0
    private var eq04: Long = 0
    private var lotId: Long = 0
    private var resinId: Long = 0

    @BeforeEach
    fun `설비 둘과 LOT 하나를 넣는다`() {
        eq03 = masterFixture.사출기("eq03")
        eq04 = masterFixture.사출기("eq04")
        resinId = masterFixture.원자재("R-ASA")
        materialFixture.입고_기록_없는_LOT(LOT, resinId)
        lotId = materialFixture.LOT_번호(LOT)
    }

    @Nested
    @DisplayName("findNextMaterialChargeId - 자재 투입의 번호를 받는다")
    inner class FindNextMaterialChargeId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `부를 때마다 더 큰 번호를 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val first = materialChargeMapper.findNextMaterialChargeId()
                val second = materialChargeMapper.findNextMaterialChargeId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("mergeMaterialCharge - 같은 설비, 같은 순번이 없을 때만 넣는다")
    inner class MergeMaterialCharge {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 순번이면 넣고 1 을 돌려준다`() {
                // given
                val charge = charge(eq03, 12)

                // when
                val inserted = materialChargeMapper.mergeMaterialCharge(charge)

                // then
                assertThat(inserted).isEqualTo(1)
                assertSameCharge(materialChargeMapper.findMaterialChargeByChargeSeq(eq03, 12), charge)
            }

            @Test
            fun `같은 설비에 같은 순번이 있으면 넣지 않고 0 을 돌려주며 있는 줄을 고치지 않는다`() {
                // given
                val first = charge(eq03, 12)
                materialChargeMapper.mergeMaterialCharge(first)

                // when
                val inserted = materialChargeMapper.mergeMaterialCharge(charge(eq03, 12).copy(qty = BigDecimal("20.000")))

                // then
                assertThat(inserted).isZero()
                assertSameCharge(materialChargeMapper.findMaterialChargeByChargeSeq(eq03, 12), first)
            }

            @Test
            fun `다른 설비의 같은 순번은 따로 넣는다`() {
                // given
                materialChargeMapper.mergeMaterialCharge(charge(eq03, 12))

                // when
                val inserted = materialChargeMapper.mergeMaterialCharge(charge(eq04, 12))

                // then
                assertThat(inserted).isEqualTo(1)
                assertThat(materialFixture.투입들()).extracting("equipmentId").containsExactly(eq03, eq04)
            }
        }
    }

    @Nested
    @DisplayName("findMaterialChargeByChargeSeq - 설비와 순번으로 투입 하나를 찾는다")
    inner class FindMaterialChargeByChargeSeq {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 순번이면 null 이다`() {
                // given: 투입이 하나도 없다

                // when & then
                assertThat(materialChargeMapper.findMaterialChargeByChargeSeq(eq03, 12)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findMaterialChargeLines - 설비의 구간 안 투입과 자재마다 구간 직전의 투입을 LOT 와 함께 읽는다")
    inner class FindMaterialChargeLines {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간 안의 투입과 자재마다 구간 직전의 마지막 투입을 시각과 순번의 순서로 읽고 다른 설비의 것은 읽지 않는다`() {
                // given: 시나리오의 공장. eq03 은 08:00 마스터배치, 10:00 LOT-A, 15:30 과 16:00 LOT-B, eq04 는 15:00 LOT-B
                시나리오의_투입()

                // when
                val lines = materialChargeMapper.findMaterialChargeLines(eq03, at(0, 0), at(14, 0), at(18, 0))

                // then
                assertThat(lines).extracting("chargeSeq", "lotNo", "itemCode", "beforeRange")
                    .containsExactly(
                        tuple(10L, "LOT-MB-1", "R-MB-BK", true),
                        tuple(11L, "LOT-A", "R-ASA", true),
                        tuple(12L, "LOT-B", "R-ASA", false),
                        tuple(13L, "LOT-B", "R-ASA", false),
                    )
                assertThat(lines.first().qty).isEqualByComparingTo("5")
                assertThat(lines).extracting("supplierName", "receivedAt").containsOnly(tuple(null, null))
            }

            @Test
            fun `구간 전의 투입은 자재마다 가장 늦은 하나만 읽는다`() {
                // given: MCH-03. 17:00 전의 수지는 10:00, 15:30, 16:00 셋이고 16:00 이 마지막이다
                시나리오의_투입()

                // when
                val lines = materialChargeMapper.findMaterialChargeLines(eq03, at(0, 0), at(17, 0), at(18, 0))

                // then
                assertThat(lines).extracting("chargeSeq", "beforeRange").containsExactly(tuple(10L, true), tuple(13L, true))
            }

            @Test
            fun `구간의 끝에 부은 것은 읽지 않고 시작에 부은 것은 구간 안으로 읽는다`() {
                // given: 시작 포함, 끝 미포함
                시나리오의_투입()

                // when
                val lines = materialChargeMapper.findMaterialChargeLines(eq03, at(0, 0), at(15, 30), at(16, 0))

                // then
                assertThat(lines).extracting("chargeSeq", "beforeRange").containsExactly(tuple(10L, true), tuple(11L, true), tuple(12L, false))
            }

            @Test
            fun `투입이 하나도 없으면 빈 목록이다`() {
                // given: 따로 준비할 것이 없다

                // when & then
                assertThat(materialChargeMapper.findMaterialChargeLines(eq03, at(0, 0), at(14, 0), at(18, 0))).isEmpty()
            }

            @Test
            fun `거슬러 볼 시작보다 앞에 부은 것은 구간 전의 투입으로 읽지 않고 시작에 부은 것은 읽는다`() {
                // given: MCH-03. 마스터배치는 08:00, 수지는 10:00 에 부었다
                시나리오의_투입()

                // when
                val fromNine = materialChargeMapper.findMaterialChargeLines(eq03, at(9, 0), at(14, 0), at(18, 0))
                val fromEight = materialChargeMapper.findMaterialChargeLines(eq03, at(8, 0), at(14, 0), at(18, 0))

                // then
                assertThat(fromNine).extracting("chargeSeq", "beforeRange").containsExactly(tuple(11L, true), tuple(12L, false), tuple(13L, false))
                assertThat(fromEight).extracting("chargeSeq").containsExactly(10L, 11L, 12L, 13L)
            }
        }
    }

    private fun 시나리오의_투입() {
        materialFixture.입고_기록_없는_LOT("LOT-A", resinId)
        materialFixture.입고_기록_없는_LOT("LOT-B", resinId)
        materialFixture.입고_기록_없는_LOT("LOT-MB-1", masterFixture.원자재("R-MB-BK"))
        materialFixture.투입(eq03, 10, "LOT-MB-1", "5", at(8, 0))
        materialFixture.투입(eq03, 11, "LOT-A", "25", at(10, 0))
        materialFixture.투입(eq03, 12, "LOT-B", "25", at(15, 30))
        materialFixture.투입(eq03, 13, "LOT-B", "25", at(16, 0))
        materialFixture.투입(eq04, 5, "LOT-B", "25", at(15, 0))
    }

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)

    // DB 는 25.000 을 25 로 돌려주므로 양은 자릿수를 빼고 값으로 견준다
    private fun assertSameCharge(
        actual: MaterialCharge?,
        expected: MaterialCharge,
    ) {
        assertThat(actual).usingRecursiveComparison()
            .withComparatorForType(BigDecimal::compareTo, BigDecimal::class.java)
            .isEqualTo(expected)
    }

    private fun charge(
        equipmentId: Long,
        chargeSeq: Long,
    ) = MaterialCharge(
        materialChargeMapper.findNextMaterialChargeId(), equipmentId, chargeSeq, lotId, BigDecimal("25.000"),
        LocalDateTime.of(2026, 11, 24, 13, 42, 9, 150_000_000),
    )

    companion object {
        private const val LOT = "LOT-R-ASA-2643A7"
    }
}
