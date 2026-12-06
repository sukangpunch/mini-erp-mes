package com.minierp.core.sse.facade

import com.minierp.core.master.domain.Equipment
import com.minierp.core.master.domain.Line
import com.minierp.core.master.domain.LineType
import com.minierp.core.master.service.EquipmentService
import com.minierp.core.master.service.LineService
import com.minierp.core.production.domain.EquipmentStatus
import com.minierp.core.production.domain.EquipmentStatusLog
import com.minierp.core.production.event.EquipmentStatusChangedEvent
import com.minierp.core.production.service.EquipmentStatusLogService
import com.minierp.core.sse.domain.StreamEvent
import com.minierp.core.sse.dto.internal.StreamMessageDto
import com.minierp.core.sse.dto.response.EquipmentSnapshotResponse
import com.minierp.core.sse.dto.response.EquipmentStatusResponse
import com.minierp.core.sse.dto.response.LineSnapshotResponse
import com.minierp.core.sse.support.StreamBroadcaster
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 공장 화면에 흘려보낼 것을 서비스 없이 확인한다. 실제로 붙어 받는 것은 StreamControllerTest 가 본다. */
class StreamFacadeUnitTest {

    private val equipmentService = mockk<EquipmentService>()
    private val lineService = mockk<LineService>()
    private val equipmentStatusLogService = mockk<EquipmentStatusLogService>()
    private val streamBroadcaster = StreamBroadcaster()
    private val streamFacade = StreamFacade(equipmentService, lineService, equipmentStatusLogService, streamBroadcaster)

    @Nested
    @DisplayName("stream - 지금 상태를 먼저 주고 이어서 바뀐 것을 준다")
    inner class Stream {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `첫 소식은 라인 순서대로 줄 안의 설비를 코드 순서로 담은 지금 상태이고 기록이 없는 설비는 비어 있다`(): Unit = runBlocking {
                // given: SCR-01-1, SCR-01-2, SCR-04-1. 설비는 서비스가 코드 순서로 준다
                factory()
                every { equipmentStatusLogService.findCurrent() } returns listOf(log(EQ01, EquipmentStatus.DOWN, AT_14_00, "히터 단선"))

                // when
                val first = withTimeout(WAIT_MILLIS) { streamFacade.stream().take(1).toList() }.single()

                // then
                assertThat(first).isEqualTo(
                    StreamMessageDto(
                        StreamEvent.EQUIPMENT_SNAPSHOT,
                        EquipmentSnapshotResponse(
                            listOf(
                                LineSnapshotResponse(
                                    "사출 1라인", LineType.INJECTION,
                                    listOf(
                                        EquipmentStatusResponse("eq01", EquipmentStatus.DOWN, AT_14_00, "히터 단선"),
                                        EquipmentStatusResponse("eq02", null, null, null),
                                    ),
                                ),
                                LineSnapshotResponse("조립 1라인", LineType.ASSEMBLY, listOf(EquipmentStatusResponse("as01", null, null, null))),
                            ),
                        ),
                    ),
                )
            }

            @Test
            fun `지금 상태를 읽는 사이에 바뀐 것도 지금 상태 뒤에 온다`(): Unit = runBlocking {
                // given: SCR-01-3. 지금 상태를 읽는 도중에 eq01 의 상태가 바뀐다
                factory()
                every { equipmentStatusLogService.findCurrent() } answers {
                    streamFacade.publishStatus(EquipmentStatusChangedEvent(EQ01, EquipmentStatus.RUNNING, AT_14_20, null))
                    emptyList()
                }

                // when
                val messages = withTimeout(WAIT_MILLIS) { streamFacade.stream().take(2).toList() }

                // then
                assertThat(messages.map { it.event }).containsExactly(StreamEvent.EQUIPMENT_SNAPSHOT, StreamEvent.EQUIPMENT_STATUS)
                assertThat(messages[1].data).isEqualTo(EquipmentStatusResponse("eq01", EquipmentStatus.RUNNING, AT_14_20, null))
            }
        }
    }

    @Nested
    @DisplayName("publishStatus - 바뀐 지금 상태를 붙은 화면에 보낸다")
    inner class PublishStatus {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비 번호를 설비 코드로 바꿔 보낸다`(): Unit = runBlocking {
                // given: SCR-02-1
                factory()
                every { equipmentStatusLogService.findCurrent() } returns emptyList()
                val received = streamFacade.stream()

                // when
                val messages = withTimeout(WAIT_MILLIS) {
                    val collected = mutableListOf<StreamMessageDto>()
                    received.take(2).collect {
                        collected += it
                        if (it.event == StreamEvent.EQUIPMENT_SNAPSHOT) {
                            streamFacade.publishStatus(EquipmentStatusChangedEvent(AS01, EquipmentStatus.SETUP, AT_14_20, null))
                        }
                    }
                    collected
                }

                // then
                assertThat(messages[1]).isEqualTo(
                    StreamMessageDto(StreamEvent.EQUIPMENT_STATUS, EquipmentStatusResponse("as01", EquipmentStatus.SETUP, AT_14_20, null)),
                )
            }
        }
    }

    private fun factory() {
        every { lineService.findAll() } returns listOf(Line(INJECTION, "사출 1라인", LineType.INJECTION), Line(ASSEMBLY, "조립 1라인", LineType.ASSEMBLY))
        every { equipmentService.findAll() } returns listOf(
            Equipment(AS01, ASSEMBLY, "as01", "조립기 01", null),
            Equipment(EQ01, INJECTION, "eq01", "사출기 01", 850),
            Equipment(EQ02, INJECTION, "eq02", "사출기 02", 850),
        )
    }

    private fun log(
        equipmentId: Long,
        status: EquipmentStatus,
        startedAt: LocalDateTime,
        reason: String?,
    ) = EquipmentStatusLog(900, equipmentId, 87, status, startedAt, null, null, reason)

    companion object {
        private const val INJECTION = 1L
        private const val ASSEMBLY = 4L
        private const val EQ01 = 11L
        private const val EQ02 = 12L
        private const val AS01 = 21L
        private const val WAIT_MILLIS = 5_000L
        private val AT_14_00: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 0)
        private val AT_14_20: LocalDateTime = LocalDateTime.of(2026, 11, 24, 14, 20)
    }
}
