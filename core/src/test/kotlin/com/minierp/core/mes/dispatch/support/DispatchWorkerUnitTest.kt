package com.minierp.core.mes.dispatch.support

import com.minierp.core.mes.dispatch.facade.DispatchFacade
import com.minierp.core.mes.dispatch.infrastructure.MqttRetainedPublisher
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * 창구 직원(발송 담당)이 표시를 받아 한 줄로 서서 거는지 파사드와 브로커 없이 확인한다(조각 1, PUB-04, PUB-05).
 * 직원은 스레드 하나라 테스트는 결과가 나올 때까지 기다린다.
 */
class DispatchWorkerUnitTest {

    private val dispatchFacade = mockk<DispatchFacade>()
    private val mqttRetainedPublisher = mockk<MqttRetainedPublisher>()
    private val onConnected = slot<() -> Unit>()
    private lateinit var dispatchWorker: DispatchWorker

    @BeforeEach
    fun `브로커에 붙어 있고 거는 일이 모두 성공한다고 답하게 한다`() {
        every { mqttRetainedPublisher.onConnected(capture(onConnected)) } just runs
        every { mqttRetainedPublisher.isEnabled() } returns true
        every { mqttRetainedPublisher.isConnected() } returns true
        every { dispatchFacade.dispatchClock() } returns true
        every { dispatchFacade.dispatchOrderLists() } returns true
        dispatchWorker = DispatchWorker(dispatchFacade, mqttRetainedPublisher, RETRY_MILLIS)
    }

    @AfterEach
    fun `직원을 멈춘다`() {
        dispatchWorker.shutdown()
    }

    @Nested
    @DisplayName("requestClock, requestOrderLists - 걸 것을 표시한다")
    inner class Request {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `표시한 것만 건다`() {
                // when
                dispatchWorker.requestOrderLists()

                // then
                await().atMost(WAIT).untilAsserted { verify(exactly = 1) { dispatchFacade.dispatchOrderLists() } }
                verify(exactly = 0) { dispatchFacade.dispatchClock() }
            }

            @Test
            fun `거는 동안 부른 쪽은 기다리지 않는다`() {
                // given: 거는 데 오래 걸린다
                val release = CountDownLatch(1)
                every { dispatchFacade.dispatchOrderLists() } answers {
                    release.await(WAIT.toMillis(), TimeUnit.MILLISECONDS)
                    true
                }

                // when
                val startedAt = System.nanoTime()
                dispatchWorker.requestOrderLists()
                val waitedMillis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis()
                release.countDown()

                // then: 경비원과 시계는 브로커를 기다리지 않는다
                assertThat(waitedMillis).isLessThan(WAIT.toMillis() / 2)
            }

            @Test
            fun `거는 중에 다시 표시하면 끝난 뒤에 DB 를 다시 읽어 한 번 더 건다`() {
                // given: 첫 번째로 거는 동안 브로커에 다시 붙어 다시 표시된다
                val calls = AtomicInteger()
                every { dispatchFacade.dispatchOrderLists() } answers {
                    if (calls.incrementAndGet() == 1) dispatchWorker.requestOrderLists()
                    true
                }

                // when
                dispatchWorker.requestOrderLists()

                // then: 나중에 건 것이 나중에 읽은 것이라 옛 목록이 새 목록을 덮지 않는다
                await().atMost(WAIT).untilAsserted { assertThat(calls.get()).isEqualTo(2) }
            }

            @Test
            fun `목록을 지울 것과 시계가 함께 표시되면 목록을 먼저 지우고 시계를 건다 (RST-08)`() {
                // given: 시뮬레이터가 새 시계를 받은 뒤에 옛 목록을 받으면 지난 공장의 작업지시를 찍는다
                val order = CopyOnWriteArrayList<String>()
                every { dispatchFacade.clearOrderLists() } answers { order += "목록 지움"; true }
                every { dispatchFacade.dispatchClock() } answers { order += "시계"; true }
                every { mqttRetainedPublisher.isConnected() } returns false
                dispatchWorker.requestClearOrderLists()
                dispatchWorker.requestClock()

                // when: 브로커에 붙는다
                every { mqttRetainedPublisher.isConnected() } returns true

                // then
                await().atMost(WAIT).untilAsserted { assertThat(order).containsExactly("목록 지움", "시계") }
            }

            @Test
            fun `다시 붙으면 시계와 목록을 전부 건다 (PUB-05-1)`() {
                // when
                onConnected.captured()

                // then
                await().atMost(WAIT).untilAsserted {
                    verify(exactly = 1) { dispatchFacade.dispatchClock() }
                    verify(exactly = 1) { dispatchFacade.dispatchOrderLists() }
                }
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `걸지 못하면 표시를 남겨 두었다가 잠시 뒤 다시 건다 (PUB-04)`() {
                // given: 처음에는 브로커가 받지 않는다
                val calls = AtomicInteger()
                every { dispatchFacade.dispatchClock() } answers { calls.incrementAndGet() >= 2 }

                // when
                dispatchWorker.requestClock()

                // then
                await().atMost(WAIT).untilAsserted { assertThat(calls.get()).isEqualTo(2) }
            }

            @Test
            fun `읽다가 오류가 나도 직원은 멈추지 않고 잠시 뒤 다시 건다`() {
                // given: 처음에는 DB 를 읽지 못한다
                val calls = AtomicInteger()
                every { dispatchFacade.dispatchOrderLists() } answers {
                    if (calls.incrementAndGet() == 1) throw IllegalStateException("연결이 끊겼다")
                    true
                }

                // when
                dispatchWorker.requestOrderLists()

                // then
                await().atMost(WAIT).untilAsserted { assertThat(calls.get()).isEqualTo(2) }
            }

            @Test
            fun `브로커를 꺼 두었으면 표시하지 않고 다시 해 보지도 않는다`() {
                // given: 테스트처럼 브로커에 붙지 않게 설정했다
                every { mqttRetainedPublisher.isEnabled() } returns false

                // when
                dispatchWorker.requestAll()

                // then: 붙을 일이 없으므로 다시 해 보는 간격의 네 배 동안 붙었는지 묻지도 걸지도 않는다
                await().during(Duration.ofMillis(RETRY_MILLIS * 4)).atMost(WAIT).untilAsserted {
                    verify(exactly = 0) { mqttRetainedPublisher.isConnected() }
                    verify(exactly = 0) { dispatchFacade.dispatchClock() }
                }
            }

            @Test
            fun `core 를 끄는 중에 온 신호는 부른 쪽에 오류를 돌려주지 않는다`() {
                // given: 직원이 이미 멈췄다
                dispatchWorker.shutdown()

                // when & then: 계획은 이미 끝난 것으로 적혔으므로 경비원이 실패하면 안 된다
                dispatchWorker.requestOrderLists()
                dispatchWorker.requestClock()
                dispatchWorker.requestAll()
            }

            @Test
            fun `브로커에 붙어 있지 않으면 걸지 않고 붙은 뒤에 건다`() {
                // given
                every { mqttRetainedPublisher.isConnected() } returns false
                dispatchWorker.requestClock()
                // 직원이 붙었는지 물어 아니라는 답을 받은 것을 본 뒤에 걸지 않았는지 확인한다
                await().atMost(WAIT).untilAsserted { verify(atLeast = 1) { mqttRetainedPublisher.isConnected() } }
                verify(exactly = 0) { dispatchFacade.dispatchClock() }

                // when
                every { mqttRetainedPublisher.isConnected() } returns true

                // then
                await().atMost(WAIT).untilAsserted { verify(exactly = 1) { dispatchFacade.dispatchClock() } }
            }
        }
    }

    companion object {
        private const val RETRY_MILLIS = 50L
        private val WAIT = Duration.ofSeconds(5)
    }
}
