package com.minierp.core.change.support

import com.minierp.core.change.domain.ChangeRequest
import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_WAITING
import com.minierp.core.change.service.ChangeRequestService
import io.mockk.every
import io.mockk.mockk
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** 기다리는 변경안이 시계를 붙잡는 손이 되는지 확인한다(APV-10). */
class ChangeRequestClockHoldUnitTest {

    private val changeRequestService = mockk<ChangeRequestService>()
    private val hold = ChangeRequestClockHold(changeRequestService)

    @Nested
    @DisplayName("heldBy - 기다리는 변경안이 있으면 붙잡는다")
    inner class HeldBy {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `기다리는 변경안이 있으면 그 번호를 담은 오류로 붙잡는다`() {
                // given: APV-10-2. 승인됨도 실행될 때까지 붙잡는다(APV-04)
                every { changeRequestService.findPending() } returns pending()

                // when
                val heldBy = hold.heldBy()

                // then
                assertThat(heldBy?.errorCode).isEqualTo(CHANGE_REQUEST_WAITING)
                assertThat(heldBy?.details).containsExactly("7")
            }

            @Test
            fun `기다리는 변경안이 없으면 붙잡지 않는다`() {
                // given
                every { changeRequestService.findPending() } returns null

                // when & then
                assertThat(hold.heldBy()).isNull()
            }
        }
    }

    private fun pending(): ChangeRequest {
        val day = LocalDate.of(2026, 11, 24)
        val at = day.atTime(9, 0)
        return ChangeRequest(7, 100, ChangeRequestStatus.APPROVED, 5, day, 3, day, at, at, at, at, "{}", "고장", 42, at, 42, at, null, null)
    }
}
