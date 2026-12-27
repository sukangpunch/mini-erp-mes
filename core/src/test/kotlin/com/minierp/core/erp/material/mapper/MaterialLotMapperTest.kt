package com.minierp.core.erp.material.mapper

import com.minierp.core.erp.material.domain.MaterialLot
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

/** 자재 LOT 를 LOT 번호로 찾고 입고 기록 없이 넣는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class MaterialLotMapperTest {

    @Autowired
    lateinit var materialLotMapper: MaterialLotMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    private var resinId: Long = 0

    @BeforeEach
    fun `수지를 넣는다`() {
        resinId = masterFixture.원자재("R-ASA")
    }

    @Nested
    @DisplayName("findNextMaterialLotId - 자재 LOT 의 번호를 받는다")
    inner class FindNextMaterialLotId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `부를 때마다 더 큰 번호를 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val first = materialLotMapper.findNextMaterialLotId()
                val second = materialLotMapper.findNextMaterialLotId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("mergeUnreceivedMaterialLot - 같은 LOT 번호가 없을 때만 입고 기록 없는 LOT 를 넣는다")
    inner class MergeUnreceivedMaterialLot {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 LOT 번호면 넣고 1 을 돌려준다`() {
                // given
                val lot = unreceived(materialLotMapper.findNextMaterialLotId(), LOT)

                // when
                val inserted = materialLotMapper.mergeUnreceivedMaterialLot(lot)

                // then
                assertThat(inserted).isEqualTo(1)
                assertThat(materialLotMapper.findMaterialLotByLotNo(LOT)).isEqualTo(lot)
            }

            @Test
            fun `이미 있는 LOT 번호면 넣지 않고 0 을 돌려주며 있는 줄을 고치지 않는다`() {
                // given
                val first = unreceived(materialLotMapper.findNextMaterialLotId(), LOT)
                materialLotMapper.mergeUnreceivedMaterialLot(first)

                // when
                val inserted = materialLotMapper.mergeUnreceivedMaterialLot(unreceived(materialLotMapper.findNextMaterialLotId(), LOT))

                // then
                assertThat(inserted).isZero()
                assertThat(materialLotMapper.findMaterialLotByLotNo(LOT)).isEqualTo(first)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `주문만 비고 입고 칸이 채워진 반쯤 채운 줄은 검사 제약이 막는다`() {
                // given: 주문, 입고 시각, 입고량, 남은 양은 모두 채우거나 모두 비운다(ck_material_lot_receipt)
                val halfFilled = unreceived(materialLotMapper.findNextMaterialLotId(), LOT).copy(receivedQty = BigDecimal("1000"))

                // when & then
                assertThatThrownBy { materialLotMapper.mergeUnreceivedMaterialLot(halfFilled) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("CK_MATERIAL_LOT_RECEIPT")
            }
        }
    }

    @Nested
    @DisplayName("findMaterialLotByLotNo - LOT 번호로 자재 LOT 하나를 찾는다")
    inner class FindMaterialLotByLotNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없는 LOT 번호면 null 이다`() {
                // given: LOT 가 하나도 없다

                // when & then
                assertThat(materialLotMapper.findMaterialLotByLotNo(LOT)).isNull()
            }
        }
    }

    private fun unreceived(
        lotId: Long,
        lotNo: String,
    ) = MaterialLot(lotId, lotNo, resinId, null, null, null, null)

    companion object {
        private const val LOT = "LOT-R-ASA-2643A7"
    }
}
