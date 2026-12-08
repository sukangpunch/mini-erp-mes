package com.minierp.core.mes.sse.listener

import com.minierp.core.mes.production.event.ProductionRecalculatedEvent
import com.minierp.core.mes.sse.facade.StreamFacade
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.dao.DataAccessResourceFailureException
import java.time.LocalDateTime

/** 실적을 다시 센 뒤 화면에 넘기는 것이 실적 계산과 경계의 일을 막지 않는지 확인한다. */
class StreamEventListenerUnitTest {

    private val streamFacade = mockk<StreamFacade>()
    private val streamEventListener = StreamEventListener(streamFacade)

    @Nested
    @DisplayName("onProductionRecalculated - 다시 센 실적을 화면에 넘긴다")
    inner class OnProductionRecalculated {

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `진척을 읽다가 실패해도 다시 세기를 부른 쪽에 오류를 올리지 않는다`() {
                // given: 진척을 읽는 DB 가 잠깐 실패한다
                val event = ProductionRecalculatedEvent(LocalDateTime.of(2026, 11, 24, 18, 0))
                every { streamFacade.publishProgress(event) } throws DataAccessResourceFailureException("연결이 끊김")

                // when, then: 교대 마감이 실패로 남지 않도록 여기서 멈춘다. 다음 1분 요약이 화면을 맞춘다(SCR-06-1)
                assertThatCode { streamEventListener.onProductionRecalculated(event) }.doesNotThrowAnyException()
                verify(exactly = 1) { streamFacade.publishProgress(event) }
            }
        }
    }
}
