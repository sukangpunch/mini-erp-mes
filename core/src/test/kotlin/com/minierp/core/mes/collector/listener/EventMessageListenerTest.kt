package com.minierp.core.mes.collector.listener

import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.mqtt5.Mqtt5BlockingClient
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import com.minierp.core.foundation.support.AmqpBrokerConfiguration
import com.minierp.core.foundation.support.BrokerContainerConfiguration
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.config.CollectorQueueConfig
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.mes.material.fixture.MaterialFixture
import com.minierp.core.mes.production.domain.EquipmentStatus
import com.minierp.core.mes.production.fixture.ProductionFixture
import com.minierp.core.mes.production.fixture.WorkOrderRef
import com.minierp.core.mes.production.fixture.WorkOrderSeed
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.amqp.core.AmqpAdmin
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import java.time.Duration
import java.util.UUID

/**
 * 시뮬레이터처럼 MQTT 로 보낸 사건이 브로커의 대기열을 지나 DB 에 쌓이는지 실제 브로커와 Oracle 에서 본다.
 * 수집기가 따로 커밋하므로 롤백으로 감싸지 않고, 끝난 뒤에 지운다.
 */
@Import(TestcontainersConfiguration::class, BrokerContainerConfiguration::class, AmqpBrokerConfiguration::class)
@SpringBootTest
class EventMessageListenerTest {

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var productionFixture: ProductionFixture

    @Autowired
    lateinit var workOrderSeed: WorkOrderSeed

    @Autowired
    lateinit var materialFixture: MaterialFixture

    @Autowired
    lateinit var amqpAdmin: AmqpAdmin

    @Autowired
    lateinit var rabbitTemplate: RabbitTemplate

    private lateinit var workOrder: WorkOrderRef
    private var workOrderNo: String = ""

    @BeforeEach
    fun `설비 eq03 과 작업지시를 넣고 따로 빼 둔 대기열을 비운다`() {
        workOrder = workOrderSeed.사출_작업지시_둘().first
        workOrderNo = "WO-20261124-${workOrder.workOrderId}"
        listOf(CYCLE_DEAD, STATUS_DEAD, CHARGE_DEAD).forEach { amqpAdmin.purgeQueue(it, false) }
    }

    @AfterEach
    fun `넣은 것을 지운다`() {
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("onCycle, onStatus - 대기열에서 사건을 꺼내 적는다")
    inner class Receive {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `설비가 MQTT 로 보낸 사이클과 상태가 대기열을 지나 DB 에 쌓인다`() {
                // given: 계약의 모양 그대로다
                val cycle = cycleJson(1201, "2026-11-24T14:05:12.418", workOrderNo)
                val status = """{"equipment": "eq03", "seq": 88, "at": "2026-11-24T14:20:00.000", "status": "DOWN", "reason": "히터 단선"}"""

                // when
                publish("factory/eq03/cycle", cycle)
                publish("factory/eq03/status", status)

                // then
                await().atMost(WAIT).untilAsserted {
                    assertThat(productionFixture.사이클_기록(workOrder.equipmentId).map { it.cycleSeq }).containsExactly(1201L)
                    assertThat(productionFixture.상태_기록(workOrder.equipmentId).map { it.status }).containsExactly(EquipmentStatus.DOWN)
                }
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId).single().cycleTimeSec).isEqualByComparingTo("55.21")
            }

            @Test
            fun `설비가 MQTT 로 보낸 자재 투입이 대기열을 지나 처음 보는 LOT 와 함께 DB 에 쌓인다`() {
                // given: 계약의 모양 그대로다
                masterFixture.원자재("R-ASA")
                val charge = """{"equipment": "eq03", "seq": 12, "at": "2026-11-24T13:42:09.150", "material": "R-ASA", "lot": "LOT-R-ASA-2643A7", "kg": 25.0}"""

                // when
                publish("factory/eq03/charge", charge)

                // then
                await().atMost(WAIT).untilAsserted {
                    assertThat(materialFixture.투입들()).extracting("chargeSeq", "lotNo").containsExactly(tuple(12L, "LOT-R-ASA-2643A7"))
                }
                assertThat(materialFixture.LOT들()).extracting("lotNo").containsExactly("LOT-R-ASA-2643A7")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `같은 순번에 다른 내용이 오면 먼저 것을 두고 나중 것은 따로 빼 두는 대기열로 간다`() {
                // given: COL-02
                publish("factory/eq03/cycle", cycleJson(1201, "2026-11-24T14:05:12.418", workOrderNo))
                await().atMost(WAIT).until { productionFixture.사이클_기록(workOrder.equipmentId).isNotEmpty() }

                // when
                publish("factory/eq03/cycle", cycleJson(1201, "2026-11-25T09:00:00.000", workOrderNo))

                // then
                val dead = checkNotNull(rabbitTemplate.receive(CYCLE_DEAD, WAIT.toMillis())) { "따로 빼 둔 대기열에 오지 않았다" }
                assertThat(String(dead.body, Charsets.UTF_8)).contains("2026-11-25T09:00:00.000")
                assertThat(productionFixture.사이클_기록(workOrder.equipmentId).single().occurredAt.dayOfMonth).isEqualTo(24)
            }

            @Test
            fun `읽지 못하는 메시지는 적지 않고 따로 빼 두는 대기열로 간다`() {
                // given: 상태가 계약에 없는 값이다
                val status = """{"equipment": "eq03", "seq": 88, "at": "2026-11-24T14:20:00.000", "status": "BROKEN", "reason": null}"""

                // when
                publish("factory/eq03/status", status)

                // then
                assertThat(rabbitTemplate.receive(STATUS_DEAD, WAIT.toMillis())).isNotNull
                assertThat(productionFixture.상태_기록(workOrder.equipmentId)).isEmpty()
            }

            @Test
            fun `모르는 자재의 투입은 적지 않고 따로 빼 두는 대기열로 간다`() {
                // given: COL-09. 자재 R-XYZ 는 DB 에 없다
                val charge = """{"equipment": "eq03", "seq": 12, "at": "2026-11-24T13:42:09.150", "material": "R-XYZ", "lot": "LOT-R-XYZ-000001", "kg": 25.0}"""

                // when
                publish("factory/eq03/charge", charge)

                // then
                assertThat(rabbitTemplate.receive(CHARGE_DEAD, WAIT.toMillis())).isNotNull
                assertThat(materialFixture.LOT들()).isEmpty()
            }
        }
    }

    companion object {
        private val WAIT: Duration = Duration.ofSeconds(20)
        private const val CYCLE_DEAD = CollectorQueueConfig.CYCLE_QUEUE + CollectorQueueConfig.DEAD_SUFFIX
        private const val STATUS_DEAD = CollectorQueueConfig.STATUS_QUEUE + CollectorQueueConfig.DEAD_SUFFIX
        private const val CHARGE_DEAD = CollectorQueueConfig.CHARGE_QUEUE + CollectorQueueConfig.DEAD_SUFFIX

        private val simulator: Mqtt5BlockingClient by lazy {
            Mqtt5Client.builder()
                .identifier("test-simulator-${UUID.randomUUID()}")
                .serverHost(BrokerContainerConfiguration.BROKER.host)
                .serverPort(BrokerContainerConfiguration.mqttPort)
                .simpleAuth()
                .username(BrokerContainerConfiguration.USERNAME)
                .password(BrokerContainerConfiguration.PASSWORD.toByteArray())
                .applySimpleAuth()
                .buildBlocking()
                .also { it.connect() }
        }

        // 사건은 QoS 1 로 보낸다(계약)
        private fun publish(
            topic: String,
            payload: String,
        ) {
            simulator.publishWith().topic(topic).qos(MqttQos.AT_LEAST_ONCE).payload(payload.toByteArray()).send()
        }

        private fun cycleJson(
            seq: Long,
            at: String,
            workOrderNo: String,
        ) = """
            {"equipment": "eq03", "seq": $seq, "at": "$at", "work_order": "$workOrderNo", "cycle_time_ms": 55214,
             "values": {"barrel_temp": 250.4, "mold_temp": 60.2, "hopper_temp": 80.1, "injection_pressure": 140.3,
                        "injection_speed": 55.0, "filling_time_sec": 4.41, "cushion": 8.0}}
        """.trimIndent()
    }
}
