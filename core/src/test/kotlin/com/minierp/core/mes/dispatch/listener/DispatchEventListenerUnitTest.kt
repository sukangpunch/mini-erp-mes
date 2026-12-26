package com.minierp.core.mes.dispatch.listener

import com.minierp.core.mes.dispatch.support.DispatchWorker
import com.minierp.core.gameclock.event.FactoryResetEvent
import com.minierp.core.gameclock.event.GameClockChangedEvent
import com.minierp.core.gameclock.event.PlanFinishedEvent
import com.minierp.core.mes.workorder.event.WorkOrderMovedEvent
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.every
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

/** 신호를 받으면 걸 것을 표시만 하고 돌아오는지 본다. 이벤트가 정말로 커밋 뒤에 오는지는 DispatchWorkerTest 가 본다. */
class DispatchEventListenerUnitTest {

    private val dispatchWorker = mockk<DispatchWorker>()
    private val dispatchEventListener = DispatchEventListener(dispatchWorker)

    @Nested
    @DisplayName("onGameClockChanged - 시계가 바뀌었다는 신호를 받는다")
    inner class OnGameClockChanged {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `시계를 걸 것으로 표시한다 (PUB-01)`() {
                // given
                every { dispatchWorker.requestClock() } just runs

                // when
                dispatchEventListener.onGameClockChanged(GameClockChangedEvent(5))

                // then
                verify(exactly = 1) { dispatchWorker.requestClock() }
            }
        }
    }

    @Nested
    @DisplayName("onPlanFinished - 계획이 끝났다는 신호를 받는다")
    inner class OnPlanFinished {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시 목록을 걸 것으로 표시한다 (PUB-02)`() {
                // given
                every { dispatchWorker.requestOrderLists() } just runs

                // when
                dispatchEventListener.onPlanFinished(PlanFinishedEvent(LocalDateTime.of(2026, 7, 3, 5, 0)))

                // then
                verify(exactly = 1) { dispatchWorker.requestOrderLists() }
            }
        }
    }

    @Nested
    @DisplayName("onWorkOrderMoved - 작업지시를 옮겼다는 신호를 받는다")
    inner class OnWorkOrderMoved {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `작업지시 목록을 다시 걸 것으로 표시한다 (WOC-04)`() {
                // given
                every { dispatchWorker.requestOrderLists() } just runs

                // when
                dispatchEventListener.onWorkOrderMoved(WorkOrderMovedEvent(100))

                // then
                verify(exactly = 1) { dispatchWorker.requestOrderLists() }
            }
        }
    }

    @Nested
    @DisplayName("onFactoryReset - 시험 서버를 처음으로 되돌렸다는 신호를 받는다")
    inner class OnFactoryReset {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `걸어 둔 작업지시 목록을 지울 것으로 표시한다 (RST-08)`() {
                // given
                every { dispatchWorker.requestClearOrderLists() } just runs

                // when
                dispatchEventListener.onFactoryReset(FactoryResetEvent)

                // then
                verify(exactly = 1) { dispatchWorker.requestClearOrderLists() }
            }
        }
    }
}
