package com.minierp.core.mes.collector.listener

import com.minierp.core.mes.collector.dto.internal.ChargeMessageDto
import com.minierp.core.mes.collector.dto.internal.CycleMessageDto
import com.minierp.core.mes.collector.dto.internal.StatusMessageDto
import com.minierp.core.mes.collector.facade.CollectorFacade
import com.minierp.core.mes.collector.infrastructure.CollectorBacklog
import com.minierp.core.global.config.CollectorQueueConfig
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.mes.production.domain.RecordOutcome
import org.slf4j.LoggerFactory
import org.springframework.amqp.AmqpRejectAndDontRequeueException
import org.springframework.amqp.core.Message
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper

/**
 * 설비의 사건을 대기열에서 꺼내 수집기의 입구에 넘긴다. 이 메서드가 끝나야 처리 확인이 가므로, 확인은 DB 에 커밋한 뒤다.
 * 실패하면 몇 번 다시 해 본 뒤 대기열에 되돌리지 않고 따로 빼 두는 대기열로 보낸다(application.yml 의 retry).
 * 적지 않을 메시지(번호가 부딪힘, 없는 설비)와 읽지 못한 메시지는 이유를 남기고 되돌리지 말라고 표시한다.
 */
@Component
class EventMessageListener(
    private val collectorFacade: CollectorFacade,

    private val collectorBacklog: CollectorBacklog,

    private val jsonMapper: JsonMapper,
) {

    @RabbitListener(queues = [CollectorQueueConfig.CYCLE_QUEUE])
    fun onCycle(message: Message) {
        receive(message) { collectorFacade.recordCycle(jsonMapper.readValue(it, CycleMessageDto::class.java)) }
    }

    @RabbitListener(queues = [CollectorQueueConfig.STATUS_QUEUE])
    fun onStatus(message: Message) {
        receive(message) { collectorFacade.recordStatus(jsonMapper.readValue(it, StatusMessageDto::class.java)) }
    }

    @RabbitListener(queues = [CollectorQueueConfig.CHARGE_QUEUE])
    fun onCharge(message: Message) {
        receive(message) { collectorFacade.recordCharge(jsonMapper.readValue(it, ChargeMessageDto::class.java)) }
    }

    private fun receive(
        message: Message,
        record: (ByteArray) -> RecordOutcome,
    ) {
        val routingKey = message.messageProperties.receivedRoutingKey
        // 경계의 일은 받는 것이 잠깐 조용해진 뒤에 돈다(CNF-06)
        collectorBacklog.markReceived()
        try {
            record(message.body)
        } catch (e: BusinessException) {
            log.warn("적지 않고 따로 뺀다: {} {} {}", routingKey, e.errorCode.code, e.details)
            throw AmqpRejectAndDontRequeueException(e.errorCode.code, e)
        } catch (e: JacksonException) {
            log.warn("읽지 못해 따로 뺀다: {} {}", routingKey, e.originalMessage)
            throw AmqpRejectAndDontRequeueException("읽지 못한 메시지", e)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(EventMessageListener::class.java)
    }
}
