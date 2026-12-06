package com.minierp.core.sse.controller

import com.minierp.core.collector.dto.internal.StatusMessageDto
import com.minierp.core.collector.exception.CollectorErrorCode.SEQ_CONFLICT
import com.minierp.core.collector.facade.CollectorFacade
import com.minierp.core.foundation.support.SseTestClient
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.master.fixture.MasterFixture
import com.minierp.core.production.domain.EquipmentStatus
import com.minierp.core.production.service.EquipmentStatusLogService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Duration
import java.time.LocalDateTime

/**
 * 공장 화면의 시나리오(docs/domain/scenarios/factory-screen.md)를 실제 포트로 붙어 확인한다.
 * 상태는 수집기의 입구로 넣고 실제로 커밋하므로 끝난 뒤 지운다. 빈 신호는 기다리지 않게 짧게 줄인다.
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["minierp.stream.heartbeat-interval=200ms"],
)
class StreamControllerTest {

    @Autowired
    lateinit var collectorFacade: CollectorFacade

    @Autowired
    lateinit var masterFixture: MasterFixture

    @Autowired
    lateinit var jsonMapper: JsonMapper

    @Autowired
    lateinit var equipmentStatusLogService: EquipmentStatusLogService

    @Autowired
    lateinit var transactionManager: PlatformTransactionManager

    @LocalServerPort
    var port: Int = 0

    private val clients = mutableListOf<SseTestClient>()
    private var eq01: Long = 0

    @BeforeEach
    fun `사출 1라인에 eq01 과 eq02, 조립 1라인에 as01 을 넣는다`() {
        // 설비 코드의 순서와 넣는 순서를 일부러 다르게 둔다
        val injection = masterFixture.라인("사출 1라인", "INJECTION")
        val assembly = masterFixture.라인("조립 1라인", "ASSEMBLY")
        masterFixture.라인의_설비(injection, "eq02")
        masterFixture.라인의_설비(assembly, "as01")
        eq01 = masterFixture.라인의_설비(injection, "eq01")
    }

    @AfterEach
    fun `붙은 것을 끊고 넣은 것을 지운다`() {
        clients.forEach { it.close() }
        masterFixture.계획과_기준정보를_지운다()
    }

    @Nested
    @DisplayName("GET /api/stream - 공장 화면에 설비 상태를 흘려보낸다")
    inner class Stream {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `붙자마자 라인 순서와 설비 코드 순서로 설비 전부의 지금 상태가 먼저 오고 기록이 없는 설비는 비어 있다`() {
                // given: SCR-01-1, SCR-01-2, SCR-04-1. eq01 은 14:00 에 고장 났고 아직 고쳐지지 않았다
                collectorFacade.recordStatus(status("eq01", 87, at(14, 0), EquipmentStatus.DOWN, "히터 단선"))

                // when
                val first = connect().nextNamed()

                // then
                assertThat(first?.name).isEqualTo("equipment.snapshot")
                assertThat(json(first?.data)).isEqualTo(
                    json(
                        """
                        {"lines":[
                          {"name":"사출 1라인","type":"INJECTION","equipment":[
                            {"code":"eq01","status":"DOWN","since":"2026-11-24T14:00:00","reason":"히터 단선"},
                            {"code":"eq02","status":null,"since":null,"reason":null}]},
                          {"name":"조립 1라인","type":"ASSEMBLY","equipment":[
                            {"code":"as01","status":null,"since":null,"reason":null}]}]}
                        """,
                    ),
                )
            }

            @Test
            fun `새 상태가 지금 상태가 되면 그 설비의 상태만 온다`() {
                // given: SCR-02-1
                collectorFacade.recordStatus(status("eq01", 87, at(14, 0), EquipmentStatus.DOWN, "히터 단선"))
                val client = connect()
                client.nextNamed()

                // when
                collectorFacade.recordStatus(status("eq01", 88, at(14, 20), EquipmentStatus.RUNNING, null))

                // then
                val next = client.nextNamed()
                assertThat(next?.name).isEqualTo("equipment.status")
                assertThat(json(next?.data))
                    .isEqualTo(json("""{"code":"eq01","status":"RUNNING","since":"2026-11-24T14:20:00","reason":null}"""))
            }

            @Test
            fun `늦게 온 옛 상태와 다시 온 상태와 내용이 다른 상태는 보내지 않는다`() {
                // given: SCR-02-2, SCR-02-3. 88 이 먼저 와서 지금 상태다
                collectorFacade.recordStatus(status("eq01", 88, at(14, 20), EquipmentStatus.RUNNING, null))
                val client = connect()
                client.nextNamed()

                // when: 87 이 늦게 오고, 88 이 다시 오고, 88 에 다른 내용이 온다. 끝으로 89 가 온다
                collectorFacade.recordStatus(status("eq01", 87, at(14, 0), EquipmentStatus.DOWN, "히터 단선"))
                collectorFacade.recordStatus(status("eq01", 88, at(14, 20), EquipmentStatus.RUNNING, null))
                assertThatThrownBy { collectorFacade.recordStatus(status("eq01", 88, at(14, 25), EquipmentStatus.IDLE, null)) }
                    .isInstanceOfSatisfying(BusinessException::class.java) { assertThat(it.errorCode).isEqualTo(SEQ_CONFLICT) }
                collectorFacade.recordStatus(status("eq01", 89, at(14, 35), EquipmentStatus.IDLE, null))

                // then: 그 사이의 셋은 오지 않고 89 가 다음으로 온다
                assertThat(json(client.nextNamed()?.data))
                    .isEqualTo(json("""{"code":"eq01","status":"IDLE","since":"2026-11-24T14:35:00","reason":null}"""))
            }

            @Test
            fun `지금 상태로 적었어도 커밋되지 않고 되돌아가면 보내지 않는다`() {
                // given: SCR-02-4. 상태를 적는 일이 더 큰 트랜잭션 안에서 돌다가 그 트랜잭션이 되돌아간다
                val client = connect()
                client.nextNamed()

                // when
                TransactionTemplate(transactionManager).executeWithoutResult {
                    equipmentStatusLogService.record(eq01, 88, EquipmentStatus.RUNNING, at(14, 20), null)
                    it.setRollbackOnly()
                }
                collectorFacade.recordStatus(status("eq02", 1, at(14, 10), EquipmentStatus.SETUP, null))

                // then: 되돌아간 eq01 의 88 은 오지 않고 eq02 가 다음으로 온다
                assertThat(json(client.nextNamed()?.data))
                    .isEqualTo(json("""{"code":"eq02","status":"SETUP","since":"2026-11-24T14:10:00","reason":null}"""))
            }

            @Test
            fun `바뀐 것이 없어도 빈 신호가 온다`() {
                // given: SCR-03-2. 화면은 빈 신호가 끊기면 연결이 끊긴 것으로 안다
                val client = connect()
                client.nextNamed()

                // when
                val next = client.next(Duration.ofSeconds(2))

                // then: 브라우저의 EventSource 가 화면 코드에 넘기도록 이름 있는 이벤트로 온다
                assertThat(next?.name).isEqualTo("heartbeat")
                assertThat(json(next?.data)).isEqualTo(json("{}"))
            }
        }
    }

    private fun connect(): SseTestClient = SseTestClient("http://localhost:$port/api/stream").also { clients += it }

    private fun json(text: String?): JsonNode = jsonMapper.readTree(checkNotNull(text) { "이벤트가 오지 않았다" })

    private fun status(
        equipment: String,
        seq: Long,
        at: LocalDateTime,
        status: EquipmentStatus,
        reason: String?,
    ): StatusMessageDto = StatusMessageDto(equipment, seq, at, status, reason)

    private fun at(
        hour: Int,
        minute: Int,
    ): LocalDateTime = LocalDateTime.of(2026, 11, 24, hour, minute)
}
