package com.minierp.core.master.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import org.assertj.core.api.Assertions.tuple
import java.math.BigDecimal

/** 금형과 설비의 조합을 읽는 SQL 을 실제 Oracle 에서 확인한다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class MoldMapperTest {

    @Autowired
    lateinit var moldMapper: MoldMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Nested
    @DisplayName("countAvailableByItemId - 그 품목을 만드는 쓸 수 있는 금형을 센다")
    inner class CountAvailableByItemId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `정비 중인 금형과 다른 품목의 금형은 세지 않는다`() {
                // given: S-LH 의 금형 셋 가운데 하나가 정비 중이고, S-RH 의 금형이 하나 있다
                val lh = masterFixture.반제품("S-LH")
                val rh = masterFixture.반제품("S-RH")
                masterFixture.금형("M-01", lh)
                masterFixture.금형("M-02", lh)
                masterFixture.금형("M-03", lh, inMaintenance = true)
                masterFixture.금형("M-09", rh)

                // when & then
                assertThat(moldMapper.countAvailableByItemId(lh)).isEqualTo(2)
            }

            @Test
            fun `금형이 없으면 0을 돌려준다`() {
                // given: 품목만 있다
                val lh = masterFixture.반제품("S-LH")

                // when & then
                assertThat(moldMapper.countAvailableByItemId(lh)).isZero()
            }
        }
    }

    @Nested
    @DisplayName("findCavityCount - 금형의 칸 수를 읽는다")
    inner class FindCavityCount {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 금형의 칸 수를 돌려주고 없는 금형이면 null 을 돌려준다`() {
                // given
                val moldId = masterFixture.금형("M-01", masterFixture.반제품("S-LH"), cavityCount = 4)

                // when & then
                assertThat(moldMapper.findCavityCount(moldId)).isEqualTo(4)
                assertThat(moldMapper.findCavityCount(999_999_999)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findIdByMoldCode - 금형 코드로 번호를 찾는다")
    inner class FindIdByMoldCode {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `그 코드의 번호를 돌려주고 없는 코드면 null 을 돌려준다`() {
                // given
                val moldId = masterFixture.금형("M-01", masterFixture.반제품("S-LH"))

                // when & then
                assertThat(moldMapper.findIdByMoldCode("M-01")).isEqualTo(moldId)
                assertThat(moldMapper.findIdByMoldCode("M-99")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findOptionsByItemId - 쓸 수 있는 금형과 올릴 수 있는 설비의 조합을 읽는다")
    inner class FindOptionsByItemId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `금형마다 올릴 수 있는 설비마다 한 줄씩, 금형 코드와 설비 코드의 순서로 돌려준다`() {
                // given: M-01 은 eq03 과 eq05 에, M-02 는 eq05 에 올릴 수 있다
                val lh = masterFixture.반제품("S-LH")
                val eq05 = masterFixture.사출기("eq05")
                val eq03 = masterFixture.사출기("eq03")
                val m02 = masterFixture.금형("M-02", lh, cavityCount = 4, expectedYield = "0.95")
                val m01 = masterFixture.금형("M-01", lh)
                masterFixture.금형을_올릴_수_있다(m02, eq05, cycleTimeSec = "50")
                masterFixture.금형을_올릴_수_있다(m01, eq05, cycleTimeSec = "47.5")
                masterFixture.금형을_올릴_수_있다(m01, eq03, cycleTimeSec = "45")

                // when
                val options = moldMapper.findOptionsByItemId(lh)

                // then
                assertThat(options).extracting("moldCode", "equipmentCode", "cavityCount").containsExactly(
                    tuple("M-01", "eq03", 2L),
                    tuple("M-01", "eq05", 2L),
                    tuple("M-02", "eq05", 4L),
                )
                val first = options.first()
                assertThat(first.moldId).isEqualTo(m01)
                assertThat(first.equipmentId).isEqualTo(eq03)
                assertThat(first.expectedYield).isEqualByComparingTo(BigDecimal("0.98"))
                assertThat(options[1].stdCycleTimeSec).isEqualByComparingTo(BigDecimal("47.5"))
            }

            @Test
            fun `정비 중인 금형과 다른 품목의 금형과 올릴 설비가 없는 금형은 나오지 않는다`() {
                // given
                val lh = masterFixture.반제품("S-LH")
                val rh = masterFixture.반제품("S-RH")
                val eq03 = masterFixture.사출기("eq03")
                masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-01", lh, inMaintenance = true), eq03)
                masterFixture.금형을_올릴_수_있다(masterFixture.금형("M-09", rh), eq03)
                masterFixture.금형("M-02", lh)

                // when & then
                assertThat(moldMapper.findOptionsByItemId(lh)).isEmpty()
            }
        }
    }
}
