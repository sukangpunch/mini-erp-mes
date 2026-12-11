package com.minierp.core.mes.production.mapper

import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import com.minierp.core.mes.production.fixture.ProductionFixture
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
import java.time.LocalDateTime

/** 설비 상태를 넣고 이웃을 찾고 고치는 SQL 을 실제 Oracle 에서 확인한다. 설비 둘(eq03, eq04)의 상태가 섞이지 않는지도 본다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class EquipmentStatusLogMapperTest {

    @Autowired
    lateinit var equipmentStatusLogMapper: EquipmentStatusLogMapper

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    private var eq03: Long = 0
    private var eq04: Long = 0

    @BeforeEach
    fun `설비 둘을 넣는다`() {
        eq03 = masterFixture.사출기("eq03")
        eq04 = masterFixture.사출기("eq04")
    }

    @Nested
    @DisplayName("findNextEquipmentStatusLogId - 상태 기록의 번호를 받는다")
    inner class FindNextEquipmentStatusLogId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `부를 때마다 더 큰 번호를 받는다`() {
                // given: 따로 준비할 것이 없다

                // when
                val first = equipmentStatusLogMapper.findNextEquipmentStatusLogId()
                val second = equipmentStatusLogMapper.findNextEquipmentStatusLogId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("mergeEquipmentStatusLog - 같은 설비, 같은 순번이 없을 때만 넣는다")
    inner class MergeEquipmentStatusLog {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `없으면 넣고 1 을 돌려준다`() {
                // given
                val log = log(eq03, 88, at(14, 20), EquipmentStatus.DOWN, "히터 단선", endedAt = at(14, 35))

                // when
                val inserted = equipmentStatusLogMapper.mergeEquipmentStatusLog(log)

                // then
                assertThat(inserted).isEqualTo(1)
                assertThat(productionFixture.상태_기록(eq03)).containsExactly(log)
            }

            @Test
            fun `같은 설비, 같은 순번이 있으면 내용이 달라도 고치지 않고 0 을 돌려준다`() {
                // given
                val first = log(eq03, 88, at(14, 20), EquipmentStatus.DOWN, "히터 단선")
                equipmentStatusLogMapper.mergeEquipmentStatusLog(first)

                // when
                val inserted = equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 88, at(9, 0), EquipmentStatus.SETUP, null))

                // then
                assertThat(inserted).isEqualTo(0)
                assertThat(productionFixture.상태_기록(eq03)).containsExactly(first)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `끝이 시작보다 빠르면 DB 가 거절한다`() {
                // given
                val log = log(eq03, 88, at(14, 20), EquipmentStatus.DOWN, "히터 단선", endedAt = at(14, 0))

                // when & then
                assertThatThrownBy { equipmentStatusLogMapper.mergeEquipmentStatusLog(log) }.isInstanceOf(DataIntegrityViolationException::class.java)
            }
        }
    }

    @Nested
    @DisplayName("findByStatusSeq - 설비와 순번으로 상태 하나를 읽는다")
    inner class FindByStatusSeq {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있으면 그 줄을 돌려준다`() {
                // given
                val log = log(eq03, 88, at(14, 20), EquipmentStatus.DOWN, "히터 단선")
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log)
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq04, 88, at(14, 20), EquipmentStatus.RUNNING, null))

                // when & then
                assertThat(equipmentStatusLogMapper.findByStatusSeq(eq03, 88)).isEqualTo(log)
            }

            @Test
            fun `없으면 null 을 돌려준다`() {
                // given: 상태가 없다

                // when & then
                assertThat(equipmentStatusLogMapper.findByStatusSeq(eq03, 88)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findStartedAtOfNext - 순번이 바로 뒤인 상태의 시작을 읽는다")
    inner class FindStartedAtOfNext {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `뒤의 순번 중 가장 작은 것의 시작을 그 설비에서만 찾는다`() {
                // given: 89 와 91 이 있고, 다른 설비에는 88 보다 바로 뒤인 89 가 더 이르다
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 91, at(15, 10), EquipmentStatus.IDLE, null))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 89, at(14, 35), EquipmentStatus.RUNNING, null))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq04, 89, at(14, 30), EquipmentStatus.RUNNING, null))

                // when & then
                assertThat(equipmentStatusLogMapper.findStartedAtOfNext(eq03, 88)).isEqualTo(at(14, 35))
            }

            @Test
            fun `뒤의 순번이 없으면 null 을 돌려준다`() {
                // given: 앞의 순번만 있다
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 87, at(14, 0), EquipmentStatus.RUNNING, null))

                // when & then
                assertThat(equipmentStatusLogMapper.findStartedAtOfNext(eq03, 88)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("updateEndedAtOfPrevious - 순번이 바로 앞인 상태의 끝을 고친다")
    inner class UpdateEndedAtOfPrevious {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `앞의 순번 중 가장 큰 것의 끝만 그 설비에서 고친다`() {
                // given: 89 가 먼저 와서 87 의 끝이 14:35 로 잡혀 있다
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 86, at(13, 0), EquipmentStatus.SETUP, null, endedAt = at(14, 0)))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 87, at(14, 0), EquipmentStatus.RUNNING, null, endedAt = at(14, 35)))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 89, at(14, 35), EquipmentStatus.RUNNING, null))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq04, 87, at(14, 0), EquipmentStatus.RUNNING, null))

                // when
                val updated = equipmentStatusLogMapper.updateEndedAtOfPrevious(eq03, 88, at(14, 20))

                // then
                assertThat(updated).isEqualTo(1)
                assertThat(productionFixture.상태_기록(eq03).map { it.statusSeq to it.endedAt })
                    .containsExactly(86L to at(14, 0), 87L to at(14, 20), 89L to null)
                assertThat(productionFixture.상태_기록(eq04).single().endedAt).isNull()
            }

            @Test
            fun `앞의 순번이 없으면 아무것도 고치지 않고 0 을 돌려준다`() {
                // given: 뒤의 순번만 있다
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 89, at(14, 35), EquipmentStatus.RUNNING, null))

                // when & then
                assertThat(equipmentStatusLogMapper.updateEndedAtOfPrevious(eq03, 88, at(14, 20))).isEqualTo(0)
            }
        }
    }

    @Nested
    @DisplayName("findCurrentStatuses - 설비마다의 지금 상태를 읽는다")
    inner class FindCurrentStatuses {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비마다 끝이 비어 있는 상태 하나를 돌려주고 상태 기록이 없는 설비는 빠진다`() {
                // given: eq03 은 87 이 지나고 88 이 지금이다. eq04 는 87 이 지금이다. eq05 는 기록이 없다
                masterFixture.사출기("eq05")
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 87, at(14, 0), EquipmentStatus.DOWN, "히터 단선", endedAt = at(14, 20)))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 88, at(14, 20), EquipmentStatus.RUNNING, null))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq04, 87, at(14, 0), EquipmentStatus.IDLE, null))

                // when
                val current = equipmentStatusLogMapper.findCurrentStatuses()

                // then
                assertThat(current.map { Triple(it.equipmentId, it.statusSeq, it.status) }).containsExactlyInAnyOrder(
                    Triple(eq03, 88L, EquipmentStatus.RUNNING),
                    Triple(eq04, 87L, EquipmentStatus.IDLE),
                )
            }

            @Test
            fun `상태 기록이 없으면 빈 목록을 돌려준다`() {
                // given: 설비만 있다
                // when & then
                assertThat(equipmentStatusLogMapper.findCurrentStatuses()).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("findBetween - 설비 하나의 상태 가운데 구간에 걸친 것을 읽는다")
    inner class FindBetween {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간에 조금이라도 걸친 상태를 순번의 순서로 돌려주고 다른 설비의 것과 구간 밖의 것은 뺀다`() {
                // given: eq03 이 13시부터 돌다 14:20 에 멈추고 14:35 부터 다시 돈다. eq04 도 같은 시각에 멈췄다
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 86, at(12, 0), EquipmentStatus.IDLE, null, endedAt = at(13, 0)))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 87, at(13, 0), EquipmentStatus.RUNNING, null, endedAt = at(14, 20)))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 88, at(14, 20), EquipmentStatus.DOWN, "히터 단선", endedAt = at(14, 35)))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 89, at(14, 35), EquipmentStatus.RUNNING, null))
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq04, 50, at(14, 20), EquipmentStatus.DOWN, "금형 막힘", endedAt = at(14, 30)))

                // when: 14시부터 15시까지
                val logs = equipmentStatusLogMapper.findBetween(eq03, at(14, 0), at(15, 0))

                // then: 13시에 시작해 14:20 에 끝난 것도 걸치고, 끝이 비어 있는 지금 상태도 걸친다. 13시에 끝난 것은 빠진다
                assertThat(logs.map { Triple(it.statusSeq, it.status, it.reason) }).containsExactly(
                    Triple(87L, EquipmentStatus.RUNNING, null),
                    Triple(88L, EquipmentStatus.DOWN, "히터 단선"),
                    Triple(89L, EquipmentStatus.RUNNING, null),
                )
            }

            @Test
            fun `구간의 끝에 시작한 상태는 뺀다`() {
                // given: 15시 정각에 시작한 상태
                equipmentStatusLogMapper.mergeEquipmentStatusLog(log(eq03, 90, at(15, 0), EquipmentStatus.IDLE, null))

                // when & then: 구간은 시작을 넣고 끝을 넣지 않는다
                assertThat(equipmentStatusLogMapper.findBetween(eq03, at(14, 0), at(15, 0))).isEmpty()
            }
        }
    }

    private fun log(
        equipmentId: Long,
        statusSeq: Long,
        startedAt: LocalDateTime,
        status: EquipmentStatus,
        reason: String?,
        endedAt: LocalDateTime? = null,
    ) = EquipmentStatusLog(
        equipmentStatusLogMapper.findNextEquipmentStatusLogId(), equipmentId, statusSeq, status, startedAt, endedAt, null, reason,
    )

    companion object {
        private fun at(
            hour: Int,
            minute: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
    }
}
