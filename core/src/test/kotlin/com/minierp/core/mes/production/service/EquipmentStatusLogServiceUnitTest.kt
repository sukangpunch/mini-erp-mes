package com.minierp.core.mes.production.service

import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import com.minierp.core.mes.production.domain.RecordOutcome
import com.minierp.core.mes.production.event.EquipmentStatusChangedEvent
import com.minierp.core.mes.production.mapper.EquipmentStatusLogMapper
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.context.ApplicationEventPublisher
import java.time.LocalDateTime

/** 설비 상태 서비스의 로직을 매퍼 없이 확인한다. SQL 은 EquipmentStatusLogMapperTest 가 본다. */
class EquipmentStatusLogServiceUnitTest {

    private val equipmentStatusLogMapper = mockk<EquipmentStatusLogMapper>()
    private val applicationEventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
    private val equipmentStatusLogService = EquipmentStatusLogService(equipmentStatusLogMapper, applicationEventPublisher)

    @Nested
    @DisplayName("record - 설비 상태 하나를 적는다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `처음 온 상태는 뒤 이웃의 시작을 끝으로 적고 앞 이웃의 끝을 이 상태의 시작으로 고친다`() {
                // given: 89(14:35)가 먼저 와 있다
                every { equipmentStatusLogMapper.findStartedAtOfNext(3, 88) } returns AT_89
                every { equipmentStatusLogMapper.findNextEquipmentStatusLogId() } returns 500
                val saved = slot<EquipmentStatusLog>()
                every { equipmentStatusLogMapper.mergeEquipmentStatusLog(capture(saved)) } returns 1
                every { equipmentStatusLogMapper.updateEndedAtOfPrevious(3, 88, AT_88) } returns 1

                // when
                val outcome = equipmentStatusLogService.record(3, 88, EquipmentStatus.DOWN, AT_88, "히터 단선")

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.RECORDED)
                assertThat(saved.captured).isEqualTo(EquipmentStatusLog(500, 3, 88, EquipmentStatus.DOWN, AT_88, AT_89, null, "히터 단선"))
                verify(exactly = 1) { equipmentStatusLogMapper.updateEndedAtOfPrevious(3, 88, AT_88) }
            }

            @Test
            fun `뒤 이웃이 이미 있어 지난 구간으로 적은 상태는 지금 상태가 바뀌었다고 알리지 않는다`() {
                // given: SCR-02-2. 89(14:35)가 먼저 와 있어 88 은 늦게 온 옛 상태다
                every { equipmentStatusLogMapper.findStartedAtOfNext(3, 88) } returns AT_89
                every { equipmentStatusLogMapper.findNextEquipmentStatusLogId() } returns 504
                every { equipmentStatusLogMapper.mergeEquipmentStatusLog(any()) } returns 1
                every { equipmentStatusLogMapper.updateEndedAtOfPrevious(3, 88, AT_88) } returns 1

                // when
                equipmentStatusLogService.record(3, 88, EquipmentStatus.DOWN, AT_88, "히터 단선")

                // then
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }

            @Test
            fun `뒤 이웃이 없으면 끝을 비워 적는다`() {
                // given
                every { equipmentStatusLogMapper.findStartedAtOfNext(3, 89) } returns null
                every { equipmentStatusLogMapper.findNextEquipmentStatusLogId() } returns 501
                val saved = slot<EquipmentStatusLog>()
                every { equipmentStatusLogMapper.mergeEquipmentStatusLog(capture(saved)) } returns 1
                every { equipmentStatusLogMapper.updateEndedAtOfPrevious(3, 89, AT_89) } returns 0

                // when
                equipmentStatusLogService.record(3, 89, EquipmentStatus.RUNNING, AT_89, null)

                // then: SCR-02-1. 끝이 비어 있으니 이 설비의 지금 상태다
                assertThat(saved.captured.endedAt).isNull()
                verify(exactly = 1) {
                    applicationEventPublisher.publishEvent(EquipmentStatusChangedEvent(3, EquipmentStatus.RUNNING, AT_89, null))
                }
            }

            @Test
            fun `같은 순번에 같은 상태, 시각, 사유가 있으면 이웃을 고치지 않고 DUPLICATE 를 돌려준다`() {
                // given
                every { equipmentStatusLogMapper.findStartedAtOfNext(3, 88) } returns AT_89
                every { equipmentStatusLogMapper.findNextEquipmentStatusLogId() } returns 502
                every { equipmentStatusLogMapper.mergeEquipmentStatusLog(any()) } returns 0
                every { equipmentStatusLogMapper.findByStatusSeq(3, 88) } returns
                    EquipmentStatusLog(400, 3, 88, EquipmentStatus.DOWN, AT_88, AT_89, null, "히터 단선")

                // when
                val outcome = equipmentStatusLogService.record(3, 88, EquipmentStatus.DOWN, AT_88, "히터 단선")

                // then
                assertThat(outcome).isEqualTo(RecordOutcome.DUPLICATE)
                verify(exactly = 0) { equipmentStatusLogMapper.updateEndedAtOfPrevious(any(), any(), any()) }
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }

            @Test
            fun `같은 순번에 상태, 시각, 사유 중 하나라도 다르면 이웃을 고치지 않고 CONFLICT 를 돌려준다`() {
                // given
                every { equipmentStatusLogMapper.findStartedAtOfNext(3, 88) } returns AT_89
                every { equipmentStatusLogMapper.findNextEquipmentStatusLogId() } returns 503
                every { equipmentStatusLogMapper.mergeEquipmentStatusLog(any()) } returns 0
                val existing = EquipmentStatusLog(400, 3, 88, EquipmentStatus.DOWN, AT_88, AT_89, null, "히터 단선")
                val others = listOf(
                    existing.copy(status = EquipmentStatus.SETUP),
                    existing.copy(startedAt = AT_88.plusMinutes(1)),
                    existing.copy(reason = "취출 걸림"),
                )

                // when & then
                others.forEach {
                    every { equipmentStatusLogMapper.findByStatusSeq(3, 88) } returns it
                    assertThat(equipmentStatusLogService.record(3, 88, EquipmentStatus.DOWN, AT_88, "히터 단선")).isEqualTo(RecordOutcome.CONFLICT)
                }
                verify(exactly = 0) { equipmentStatusLogMapper.updateEndedAtOfPrevious(any(), any(), any()) }
                verify(exactly = 0) { applicationEventPublisher.publishEvent(any<Any>()) }
            }
        }
    }

    @Nested
    @DisplayName("findCurrent - 설비마다의 지금 상태를 읽는다")
    inner class FindCurrent {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 지금 상태를 그대로 돌려준다`() {
                // given
                val current = listOf(EquipmentStatusLog(400, 3, 88, EquipmentStatus.DOWN, AT_88, null, null, "히터 단선"))
                every { equipmentStatusLogMapper.findCurrentStatuses() } returns current

                // when & then
                assertThat(equipmentStatusLogService.findCurrent()).isEqualTo(current)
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
            fun `매퍼가 읽은 구간의 상태를 그대로 돌려준다`() {
                // given
                val logs = listOf(EquipmentStatusLog(400, 3, 88, EquipmentStatus.DOWN, AT_88, AT_89, null, "히터 단선"))
                every { equipmentStatusLogMapper.findBetween(3, AT_88, AT_89) } returns logs

                // when & then
                assertThat(equipmentStatusLogService.findBetween(3, AT_88, AT_89)).isEqualTo(logs)
            }
        }
    }

    companion object {
        private val AT_88: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 20)
        private val AT_89: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 35)
    }
}
