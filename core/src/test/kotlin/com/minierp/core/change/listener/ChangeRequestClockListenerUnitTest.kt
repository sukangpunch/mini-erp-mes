package com.minierp.core.change.listener

import com.minierp.core.change.event.ChangeRequestEndedEvent
import com.minierp.core.change.event.ChangeRequestProposedEvent
import com.minierp.core.gameclock.support.GameClock
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/** 변경안의 신호를 받으면 시계를 붙잡거나 풀어 보는지 본다. 신호가 정말로 커밋 뒤에 오는지는 ChangeRequestControllerTest 가 본다. */
class ChangeRequestClockListenerUnitTest {

    private val gameClock = mockk<GameClock>()
    private val changeRequestClockListener = ChangeRequestClockListener(gameClock)

    @Nested
    @DisplayName("onProposed - 변경안이 등록됐다는 신호를 받는다")
    inner class OnProposed {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `커밋한 뒤에 변경안이 아직 기다리면 시계를 다시 붙잡도록 시계에 맡긴다`() {
                // given: 등록이 커밋되기 전에 경계의 일이 끝나 시계를 켰을 수 있다. 신호가 늦는 사이에 거절됐을 수도 있다
                every { gameClock.holdIfHeld() } just runs

                // when
                changeRequestClockListener.onProposed(ChangeRequestProposedEvent(7))

                // then: 기다리는지 보고 멈추는 것을 시계의 잠금 안에서 한 번에 한다
                verify(exactly = 1) { gameClock.holdIfHeld() }
                verify(exactly = 0) { gameClock.hold() }
            }
        }
    }

    @Nested
    @DisplayName("onEnded - 변경안이 끝났다는 신호를 받는다")
    inner class OnEnded {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `다른 손이 없고 사람이 멈춰 두지 않았으면 켜도록 시계에 맡긴다`() {
                // given
                every { gameClock.resumeIfFree() } just runs

                // when
                changeRequestClockListener.onEnded(ChangeRequestEndedEvent(7))

                // then
                verify(exactly = 1) { gameClock.resumeIfFree() }
            }
        }
    }
}
