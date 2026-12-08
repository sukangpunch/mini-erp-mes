package com.minierp.core.mes.production.service

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.fixture.ProductionFixture
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDateTime

/**
 * 상태를 넣는 것과 앞 이웃의 끝을 고치는 것이 한 트랜잭션인지 실제 Oracle 에서 확인한다.
 * 테스트를 롤백으로 감싸면 서비스의 트랜잭션이 묻히므로 실제로 커밋하게 두고 끝난 뒤 지운다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
class EquipmentStatusLogServiceTransactionalTest {

    @Autowired
    lateinit var equipmentStatusLogService: EquipmentStatusLogService

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("record - 설비 상태 하나를 적는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `새 상태를 넣고 앞 이웃의 끝을 고친 것이 함께 커밋된다`() {
                // given
                val equipmentId = masterFixture.사출기("eq03")
                equipmentStatusLogService.record(equipmentId, 87, EquipmentStatus.RUNNING, at(14, 0), null)

                // when
                val outcome = equipmentStatusLogService.record(equipmentId, 88, EquipmentStatus.DOWN, at(14, 20), "히터 단선")

                // then: 서비스가 돌아온 뒤 다른 트랜잭션에서 읽어도 둘 다 보인다
                assertThat(outcome).isEqualTo(RecordOutcome.RECORDED)
                assertThat(productionFixture.상태_기록(equipmentId).map { tuple(it.statusSeq, it.endedAt) })
                    .containsExactly(tuple(87L, at(14, 20)), tuple(88L, null))
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `앞 이웃의 끝을 고치다 실패하면 먼저 넣은 새 상태도 남지 않는다`() {
                // given: 88 의 시작이 87 의 시작보다 일러, 87 의 끝을 고치는 문장이 끝이 시작보다 이를 수 없다는 제약에 걸린다
                val equipmentId = masterFixture.사출기("eq03")
                equipmentStatusLogService.record(equipmentId, 87, EquipmentStatus.RUNNING, at(14, 0), null)

                // when & then
                assertThatThrownBy { equipmentStatusLogService.record(equipmentId, 88, EquipmentStatus.DOWN, at(13, 50), "히터 단선") }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                assertThat(productionFixture.상태_기록(equipmentId).map { tuple(it.statusSeq, it.endedAt) })
                    .containsExactly(tuple(87L, null))
            }
        }
    }

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
}
