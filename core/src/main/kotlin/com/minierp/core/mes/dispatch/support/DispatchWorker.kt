package com.minierp.core.mes.dispatch.support

import com.minierp.core.mes.dispatch.facade.DispatchFacade
import com.minierp.core.mes.dispatch.infrastructure.MqttRetainedPublisher
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 창구 직원. 신호가 오면 걸 것을 표시만 하고 돌아가게 하고, 표시된 것을 한 줄로 서서 건다(조각 1).
 * 부른 쪽(시계, 경비원)은 브로커를 기다리지 않는다. 걸지 못한 것은 표시를 남겨 잠시 뒤 다시 건다(PUB-04).
 */
@Component
class DispatchWorker(
    private val dispatchFacade: DispatchFacade,

    private val mqttRetainedPublisher: MqttRetainedPublisher,

    @Value("\${minierp.mqtt.retry-millis}") private val retryMillis: Long,
) {

    private val clearOrderListsPending = AtomicBoolean(false)
    private val clockPending = AtomicBoolean(false)
    private val orderListsPending = AtomicBoolean(false)
    private val retryScheduled = AtomicBoolean(false)

    // 직원은 한 명이다. 둘이면 먼저 옛 DB 를 읽은 쪽이 늦게 걸어 새 목록을 덮을 수 있다
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { Thread(it, THREAD_NAME).apply { isDaemon = true } }

    init {
        // 다시 붙으면 끊긴 동안 못 건 것과 브로커가 잃었을 것을 함께 메우려고 전부 건다(PUB-05)
        mqttRetainedPublisher.onConnected { requestAll() }
    }

    fun requestClock() = request(clockPending)

    fun requestOrderLists() = request(orderListsPending)

    fun requestAll() = request(clockPending, orderListsPending)

    fun requestClearOrderLists() = request(clearOrderListsPending)

    private fun request(vararg pendings: AtomicBoolean) {
        // 붙을 일이 없으면 표시해 두어도 영영 걸지 못하고 다시 해 보기만 되풀이한다
        if (!mqttRetainedPublisher.isEnabled()) return
        pendings.forEach { it.set(true) }
        try {
            executor.execute(::drain)
        } catch (e: RejectedExecutionException) {
            // core 를 끄는 중이다. 계획은 이미 끝난 것으로 적혔으므로 부른 쪽(경비원)을 실패시키지 않는다
            log.info("core 를 끄는 중이라 걸지 않는다")
        }
    }

    @PreDestroy
    fun shutdown() {
        executor.shutdownNow()
    }

    // 표시를 지운 뒤에 읽는다. 거는 동안 새 표시가 오면 끝난 뒤에 DB 를 다시 읽어 한 번 더 건다.
    // 옛 목록을 지우는 것은 시계보다 먼저다. 새 시계를 받은 시뮬레이터가 옛 목록을 받으면 안 된다(RST-08)
    private fun drain() {
        val done = mqttRetainedPublisher.isConnected() &&
            dispatch(clearOrderListsPending, dispatchFacade::clearOrderLists) &&
            (dispatch(clockPending, dispatchFacade::dispatchClock) and dispatch(orderListsPending, dispatchFacade::dispatchOrderLists))
        if (done || !(clearOrderListsPending.get() || clockPending.get() || orderListsPending.get())) return
        // 끊긴 동안 신호가 여러 번 와도 다시 해 보는 예약은 하나만 둔다
        if (retryScheduled.compareAndSet(false, true)) executor.schedule(::retry, retryMillis, TimeUnit.MILLISECONDS)
    }

    private fun dispatch(
        pending: AtomicBoolean,
        action: () -> Boolean,
    ): Boolean {
        if (!pending.getAndSet(false)) return true
        val dispatched = try {
            action()
        } catch (e: RuntimeException) {
            // 직원이 멈추면 아무것도 걸리지 않는다. 오류는 남기고 표시를 되돌려 다시 해 본다
            log.error("걸 것을 읽다가 실패했다", e)
            false
        }
        if (!dispatched) pending.set(true)
        return dispatched
    }

    private fun retry() {
        retryScheduled.set(false)
        drain()
    }

    companion object {
        private val log = LoggerFactory.getLogger(DispatchWorker::class.java)
        private const val THREAD_NAME = "dispatch"
    }
}
