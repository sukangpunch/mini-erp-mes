package com.minierp.core.mes.workorder.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.mes.workorder.domain.WorkOrder
import com.minierp.core.mes.workorder.domain.WorkOrderStatus
import com.minierp.core.mes.workorder.dto.internal.CurrentProgressDto
import com.minierp.core.mes.workorder.dto.internal.LastWorkOnEquipmentDto
import com.minierp.core.mes.workorder.dto.internal.NewWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.UnfinishedWorkOrderDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderKeyDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderProgressDto
import com.minierp.core.mes.workorder.dto.internal.WorkOrderSummaryDto
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_BOOKED_ON_OTHER_EQUIPMENT
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.MOLD_NOT_FOR_ITEM
import com.minierp.core.mes.workorder.exception.WorkOrderErrorCode.WORK_ORDER_NOT_FOUND
import com.minierp.core.mes.workorder.mapper.WorkOrderMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.tuple
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** 작업지시 서비스의 로직을 매퍼 없이 확인한다. SQL 은 WorkOrderMapperTest 가 본다. */
class WorkOrderServiceUnitTest {

    private val workOrderMapper = mockk<WorkOrderMapper>()
    private val workOrderService = WorkOrderService(workOrderMapper)

    @BeforeEach
    fun `금형이 그 품목의 것이고 다른 설비에 잡혀 있지 않다고 답하게 한다`() {
        every { workOrderMapper.countMoldsForProductionOrder(any(), any()) } returns 1
        every { workOrderMapper.countMoldOverlapsOnOtherEquipment(any(), any(), any(), any()) } returns 0
    }

    @Nested
    @DisplayName("isClosed - 작업지시가 끝났는지 본다")
    inner class IsClosed {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `끝난 작업지시면 true, 내려갔거나 도는 중이거나 취소됐으면 false 를 돌려준다`() {
                // given
                every { workOrderMapper.findStatusById(1) } returns WorkOrderStatus.CLOSED
                every { workOrderMapper.findStatusById(2) } returns WorkOrderStatus.RUNNING
                every { workOrderMapper.findStatusById(3) } returns WorkOrderStatus.RELEASED
                every { workOrderMapper.findStatusById(4) } returns WorkOrderStatus.CANCELLED

                // when & then
                assertThat(listOf(1L, 2L, 3L, 4L).map(workOrderService::isClosed)).containsExactly(true, false, false, false)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 작업지시면 WORK_ORDER_NOT_FOUND 로 알린다`() {
                // given
                every { workOrderMapper.findStatusById(9) } returns null

                // when & then
                assertThatThrownBy { workOrderService.isClosed(9) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(WORK_ORDER_NOT_FOUND) }
            }
        }
    }

    @Nested
    @DisplayName("cancelQueuedFrom - 설비에 그 작업일부터 잡혀 있는 작업지시를 취소한다")
    inner class CancelQueuedFrom {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `취소한 수를 돌려준다`() {
                // given
                every { workOrderMapper.updateCancelledOnEquipmentFrom(3, LocalDate.of(2026, 11, 25)) } returns 2

                // when & then
                assertThat(workOrderService.cancelQueuedFrom(3, LocalDate.of(2026, 11, 25))).isEqualTo(2)
            }
        }
    }

    @Nested
    @DisplayName("findUnfinished - 설비에 거는 끝나지 않은 작업지시를 읽는다")
    inner class FindUnfinished {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 작업지시를 그대로 돌려준다`() {
                // given
                val unfinished = listOf(
                    UnfinishedWorkOrderDto(3, "WO-20261124-000001", "M-01", "S-LH", 104, LocalDateTime.of(2026, 11, 24, 6, 0), LocalDateTime.of(2026, 11, 24, 12, 0), "SO-1", 1),
                )
                every { workOrderMapper.findUnfinished() } returns unfinished

                // when & then
                assertThat(workOrderService.findUnfinished()).isEqualTo(unfinished)
            }
        }
    }

    @Nested
    @DisplayName("findProgressByWorkDate - 작업일 하나의 작업지시와 그 실적의 합을 읽는다")
    inner class FindProgressByWorkDate {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 작업지시와 진척을 그대로 돌려준다`() {
                // given
                val day = LocalDate.of(2026, 11, 24)
                val row = WorkOrderProgressDto(
                    "WO-1", "eq03", "M-01", "S-LH", 100, day.atTime(6, 0), day.atTime(12, 0), WorkOrderStatus.RUNNING, 15, 30, 2, 28,
                )
                every { workOrderMapper.findProgressByWorkDate(day, 3) } returns listOf(row)

                // when & then
                assertThat(workOrderService.findProgressByWorkDate(day, 3)).containsExactly(row)
            }
        }
    }

    @Nested
    @DisplayName("findCurrentProgress - 설비마다 지금의 작업지시와 그 실적의 합을 읽는다")
    inner class FindCurrentProgress {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 것을 그대로 돌려준다`() {
                // given
                val progress = listOf(CurrentProgressDto(1, "WO-20261124-000001", WorkOrderStatus.RUNNING, "S-SM1-LH", 500, 312, 312))
                every { workOrderMapper.findCurrentProgress(day(24)) } returns progress

                // when & then
                assertThat(workOrderService.findCurrentProgress(day(24))).isEqualTo(progress)
            }
        }
    }

    @Nested
    @DisplayName("findIdOnEquipment - 설비에 잡힌 작업지시의 줄 번호를 번호로 읽는다")
    inner class FindIdOnEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 번호를 그대로 돌려주고 없으면 null 을 돌려준다`() {
                // given
                every { workOrderMapper.findIdByWorkOrderNoAndEquipmentId("WO-20261124-17", 3) } returns 17
                every { workOrderMapper.findIdByWorkOrderNoAndEquipmentId("WO-99", 3) } returns null

                // when & then
                assertThat(workOrderService.findIdOnEquipment("WO-20261124-17", 3)).isEqualTo(17)
                assertThat(workOrderService.findIdOnEquipment("WO-99", 3)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findKeyByNo - 작업지시 번호로 줄 번호와 작업일을 읽는다")
    inner class FindKeyByNo {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 것을 그대로 돌려주고 없으면 null 을 돌려준다`() {
                // given
                val key = WorkOrderKeyDto(17, LocalDate.of(2026, 11, 24))
                every { workOrderMapper.findKeyByWorkOrderNo("WO-20261124-17") } returns key
                every { workOrderMapper.findKeyByWorkOrderNo("WO-99") } returns null

                // when & then
                assertThat(workOrderService.findKeyByNo("WO-20261124-17")).isEqualTo(key)
                assertThat(workOrderService.findKeyByNo("WO-99")).isNull()
            }
        }
    }

    @Nested
    @DisplayName("findLastOnEquipment - 설비에 잡힌 마지막 작업지시를 읽는다")
    inner class FindLastOnEquipment {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 것을 그대로 돌려준다`() {
                // given
                val last = LastWorkOnEquipmentDto(moldId = 1, plannedEndAt = at(24, 12))
                every { workOrderMapper.findLastOnEquipment(EQ03) } returns last

                // when & then
                assertThat(workOrderService.findLastOnEquipment(EQ03)).isEqualTo(last)
            }
        }
    }

    @Nested
    @DisplayName("findMoldFreeAt - 금형이 비는 시각을 읽는다")
    inner class FindMoldFreeAt {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `잡힌 작업지시가 없으면 null 을 돌려준다`() {
                // given
                every { workOrderMapper.findLastEndAtByMoldId(M01) } returns null

                // when & then
                assertThat(workOrderService.findMoldFreeAt(M01)).isNull()
            }
        }
    }

    @Nested
    @DisplayName("lock - 작업지시 하나를 잠그고 읽는다")
    inner class Lock {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `있는 작업지시를 돌려준다`() {
                // given
                val workOrder = WorkOrder(41, "WO-20261124-000041", PRODUCTION_ORDER_ID, EQ03, M01, day(24), 1, 104, at(24, 6), at(24, 8), WorkOrderStatus.RELEASED)
                every { workOrderMapper.findByIdForUpdate(41) } returns workOrder

                // when & then
                assertThat(workOrderService.lock(41)).isEqualTo(workOrder)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `없는 작업지시면 알린다`() {
                // given
                every { workOrderMapper.findByIdForUpdate(41) } returns null

                // when & then
                assertThatThrownBy { workOrderService.lock(41) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(WORK_ORDER_NOT_FOUND)
            }
        }
    }

    @Nested
    @DisplayName("findActiveIds - 다시 계산할 작업지시의 번호를 읽는다")
    inner class FindActiveIds {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 읽은 것을 그대로 돌려준다`() {
                // given
                every { workOrderMapper.findActiveIdsUntil(day(24)) } returns listOf(41, 42)

                // when & then
                assertThat(workOrderService.findActiveIds(day(24))).containsExactly(41L, 42L)
            }
        }
    }

    @Nested
    @DisplayName("markRunning - 작업지시를 도는 중으로 바꾼다")
    inner class MarkRunning {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비에 내려간 상태일 때만 도는 중으로 바꾼다`() {
                // given: 이미 도는 중이면 매퍼가 0을 돌려준다. 그것은 오류가 아니다
                every { workOrderMapper.updateStatus(41, WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING) } returns 0

                // when
                workOrderService.markRunning(41)

                // then
                verify(exactly = 1) { workOrderMapper.updateStatus(41, WorkOrderStatus.RELEASED, WorkOrderStatus.RUNNING) }
            }
        }
    }

    @Nested
    @DisplayName("close - 작업지시를 끝낸다")
    inner class Close {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `도는 중이면 도는 중에서 끝낸다`() {
                // given
                every { workOrderMapper.updateStatus(41, WorkOrderStatus.RUNNING, WorkOrderStatus.CLOSED) } returns 1

                // when
                workOrderService.close(41)

                // then
                verify(exactly = 0) { workOrderMapper.updateStatus(41, WorkOrderStatus.RELEASED, WorkOrderStatus.CLOSED) }
            }

            @Test
            fun `한 번도 돌지 못했으면 설비에 내려간 상태에서 끝낸다`() {
                // given: 사이클 없이 작업일이 끝났다(RES-05-3)
                every { workOrderMapper.updateStatus(41, WorkOrderStatus.RUNNING, WorkOrderStatus.CLOSED) } returns 0
                every { workOrderMapper.updateStatus(41, WorkOrderStatus.RELEASED, WorkOrderStatus.CLOSED) } returns 1

                // when
                workOrderService.close(41)

                // then
                verify(exactly = 1) { workOrderMapper.updateStatus(41, WorkOrderStatus.RELEASED, WorkOrderStatus.CLOSED) }
            }
        }
    }

    @Nested
    @DisplayName("countOpen - 생산오더의 작업지시 가운데 끝나지 않은 것을 센다")
    inner class CountOpen {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `매퍼가 센 수를 돌려준다`() {
                // given
                every { workOrderMapper.countOpenByProductionOrder(12) } returns 2

                // when & then
                assertThat(workOrderService.countOpen(12)).isEqualTo(2L)
            }
        }
    }

    @Nested
    @DisplayName("create - 작업지시들을 만든다")
    inner class Create {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `번호는 작업일의 날짜와 순번으로 매기고 RELEASED 로 넣는다`() {
                // given: 화요일과 수요일로 나뉜 작업
                val saved = slot<List<WorkOrder>>()
                every { workOrderMapper.findNextWorkOrderIds(2) } returns listOf(42, 41)
                every { workOrderMapper.findMaxSeqNo(any(), any()) } returns null
                every { workOrderMapper.insertWorkOrders(capture(saved)) } just runs

                // when
                workOrderService.create(listOf(newWorkOrder(day(24), at(24, 6), at(25, 6), 3680), newWorkOrder(day(25), at(25, 6), at(25, 9), 480)))

                // then: 받은 번호를 작은 것부터 쓴다
                assertThat(saved.captured)
                    .extracting("workOrderId", "workOrderNo", "workDate", "seqNo", "plannedQty", "status")
                    .containsExactly(
                        tuple(41L, "WO-20261124-000041", day(24), 1L, 3680L, WorkOrderStatus.RELEASED),
                        tuple(42L, "WO-20261125-000042", day(25), 1L, 480L, WorkOrderStatus.RELEASED),
                    )
                assertThat(saved.captured.first())
                    .extracting("productionOrderId", "equipmentId", "moldId", "plannedStartAt", "plannedEndAt")
                    .containsExactly(PRODUCTION_ORDER_ID, EQ03, M01, at(24, 6), at(25, 6))
            }

            @Test
            fun `그 설비의 그 작업일에 이미 작업지시가 있으면 그다음 순번을 매긴다`() {
                // given: eq03 의 화요일에 이미 둘이 있다
                val saved = slot<List<WorkOrder>>()
                every { workOrderMapper.findNextWorkOrderIds(1) } returns listOf(41)
                every { workOrderMapper.findMaxSeqNo(EQ03, day(24)) } returns 2
                every { workOrderMapper.insertWorkOrders(capture(saved)) } just runs

                // when
                workOrderService.create(listOf(newWorkOrder(day(24), at(24, 12), at(24, 15), 100)))

                // then
                assertThat(saved.captured.single().seqNo).isEqualTo(3)
            }

            @Test
            fun `한 번에 넣는 것들이 같은 설비의 같은 작업일이면 순번을 이어서 매긴다`() {
                // given
                val saved = slot<List<WorkOrder>>()
                every { workOrderMapper.findNextWorkOrderIds(2) } returns listOf(41, 42)
                every { workOrderMapper.findMaxSeqNo(EQ03, day(24)) } returns null
                every { workOrderMapper.insertWorkOrders(capture(saved)) } just runs

                // when
                workOrderService.create(listOf(newWorkOrder(day(24), at(24, 6), at(24, 9), 100), newWorkOrder(day(24), at(24, 9), at(24, 12), 100)))

                // then
                assertThat(saved.captured).extracting("seqNo").containsExactly(1L, 2L)
            }

            @Test
            fun `만들 것이 없으면 DB 에 가지 않는다`() {
                // given: 따로 준비할 것이 없다

                // when
                workOrderService.create(emptyList())

                // then
                verify(exactly = 0) { workOrderMapper.findNextWorkOrderIds(any()) }
                verify(exactly = 0) { workOrderMapper.insertWorkOrders(any()) }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `그 생산오더의 품목을 만드는 금형이 아니면 받지 않는다`() {
                // given
                every { workOrderMapper.countMoldsForProductionOrder(PRODUCTION_ORDER_ID, M01) } returns 0

                // when & then
                assertThatThrownBy { workOrderService.create(listOf(newWorkOrder(day(24), at(24, 6), at(24, 9), 100))) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(MOLD_NOT_FOR_ITEM)
                verify(exactly = 0) { workOrderMapper.insertWorkOrders(any()) }
            }

            @Test
            fun `금형이 같은 시간에 다른 설비에 잡혀 있으면 받지 않는다`() {
                // given: 둘째 작업지시의 시간에 금형이 다른 설비에 있다
                every { workOrderMapper.countMoldOverlapsOnOtherEquipment(M01, EQ03, at(25, 6), at(25, 9)) } returns 1

                // when & then: 하나라도 겹치면 아무것도 넣지 않는다
                assertThatThrownBy {
                    workOrderService.create(listOf(newWorkOrder(day(24), at(24, 6), at(25, 6), 3680), newWorkOrder(day(25), at(25, 6), at(25, 9), 480)))
                }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode")
                    .isEqualTo(MOLD_BOOKED_ON_OTHER_EQUIPMENT)
                verify(exactly = 0) { workOrderMapper.insertWorkOrders(any()) }
            }
        }
    }

    @Nested
    @DisplayName("getPage - 작업지시 목록의 한 쪽을 응답으로 돌려준다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쪽 번호와 크기로 건너뛸 수를 계산해 읽고 전체 수를 함께 돌려준다`() {
                // given: 2 쪽(0부터)을 크기 10 으로 읽으면 20 개를 건너뛴다
                val summary = WorkOrderSummaryDto(
                    "WO-20261124-1", "eq03", "M-01", "S-LH", day(24), 100, at(24, 6), at(24, 12), WorkOrderStatus.RELEASED,
                )
                every { workOrderMapper.findSummaries(20, 10) } returns listOf(summary)
                every { workOrderMapper.countWorkOrders() } returns 21

                // when
                val page = workOrderService.getPage(2, 10)

                // then
                assertThat(page.items.map { it.workOrderNo }).containsExactly("WO-20261124-1")
                assertThat(page.items.single().equipmentCode).isEqualTo("eq03")
                assertThat(page.page).isEqualTo(2)
                assertThat(page.size).isEqualTo(10)
                assertThat(page.total).isEqualTo(21)
            }
        }
    }

    private fun newWorkOrder(
        workDate: LocalDate,
        startAt: LocalDateTime,
        endAt: LocalDateTime,
        qty: Long,
    ) = NewWorkOrderDto(PRODUCTION_ORDER_ID, EQ03, M01, workDate, startAt, endAt, qty)

    companion object {
        private const val PRODUCTION_ORDER_ID = 9L
        private const val EQ03 = 3L
        private const val M01 = 1L

        private fun day(dayOfMonth: Int): LocalDate = LocalDate.of(2026, 11, dayOfMonth)

        private fun at(
            dayOfMonth: Int,
            hour: Int,
        ): LocalDateTime = LocalDateTime.of(2026, 11, dayOfMonth, hour, 0)
    }
}
