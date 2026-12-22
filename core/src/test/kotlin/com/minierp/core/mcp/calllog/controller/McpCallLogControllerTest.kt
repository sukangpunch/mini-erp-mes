package com.minierp.core.mcp.calllog.controller

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.mcp.calllog.domain.McpCallLog
import com.minierp.core.mcp.calllog.mapper.McpCallLogMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 호출 기록 API 를 입구에서 끝까지 실제 Oracle 에서 확인한다(#189).
 * 테스트가 넣은 줄은 테스트가 끝날 때 되돌아간다(@Transactional).
 */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class McpCallLogControllerTest {

    @Autowired
    lateinit var mvc: MockMvcTester

    @Autowired
    lateinit var mcpCallLogMapper: McpCallLogMapper

    @Autowired
    lateinit var appUserMapper: AppUserMapper

    private var userId = 0L

    @BeforeEach
    fun `부르는 사람을 넣는다`() {
        userId = appUserMapper.findNextAppUserId()
        appUserMapper.insertAppUser(AppUser(userId, "caller-$userId", NO_PASSWORD, "부르는 사람"))
    }

    @Nested
    @DisplayName("GET /api/mcp/calls - 에이전트가 부른 MCP 도구의 기록을 본다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `게임 시각의 구간에서 최근에 부른 것부터 넘긴 값을 JSON 그대로 쪽을 나눠 돌려준다`() {
                // given: 12-04 오전에 셋을 불렀고, 마지막 것은 없는 설비라 실패했다. 구간 밖에 하나가 더 있다
                insert("list_equipment", AT, "{}", "OK")
                insert("get_stock", AT.plusMinutes(10), """{"itemCode":"F-LH"}""", "OK")
                insert("list_work_orders", AT.plusMinutes(20), """{"workDate":"2026-12-04","equipmentCode":"eq99"}""", "EQUIPMENT_NOT_FOUND")
                insert("get_stock", AT.plusDays(1), "{}", "OK")

                // when
                val result = mvc.get().uri("/api/mcp/calls?from=2026-12-04T06:00&to=2026-12-04T18:00&page=0&size=2").exchange()

                // then
                assertThat(result).hasStatusOk()
                val json = assertThat(result).bodyJson()
                json.extractingPath("$.total").isEqualTo(3)
                json.extractingPath("$.items[*].toolName").asArray().containsExactly("list_work_orders", "get_stock")
                json.extractingPath("$.items[0].userId").asNumber().isEqualTo(userId.toInt())
                json.extractingPath("$.items[0].calledAt").isEqualTo("2026-12-04T09:20:00")
                json.extractingPath("$.items[0].arguments.equipmentCode").isEqualTo("eq99")
                json.extractingPath("$.items[0].resultCode").isEqualTo("EQUIPMENT_NOT_FOUND")
            }

            @Test
            fun `도구 이름을 주면 그 도구의 호출만 돌려준다`() {
                // given
                insert("list_equipment", AT, "{}", "OK")
                insert("get_stock", AT.plusMinutes(10), "{}", "OK")

                // when
                val result = mvc.get().uri("/api/mcp/calls?from=2026-12-04T06:00&to=2026-12-04T18:00&toolName=get_stock").exchange()

                // then
                assertThat(result).hasStatusOk()
                val json = assertThat(result).bodyJson()
                json.extractingPath("$.total").isEqualTo(1)
                json.extractingPath("$.items[*].toolName").asArray().containsExactly("get_stock")
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `구간의 끝이 시작보다 뒤가 아니면 400 과 INVALID_REQUEST 를 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.get().uri("/api/mcp/calls?from=2026-12-04T18:00&to=2026-12-04T06:00").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
            }

            @Test
            fun `구간이 빠졌거나 모양이 틀리면 400 과 INVALID_REQUEST 를 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val missing = mvc.get().uri("/api/mcp/calls?from=2026-12-04T06:00").exchange()
                val malformed = mvc.get().uri("/api/mcp/calls?from=2026-12-04&to=2026-12-05").exchange()

                // then
                assertThat(missing).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(missing).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
                assertThat(malformed).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(malformed).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
            }

            @Test
            fun `쪽의 크기가 100 을 넘으면 400 과 INVALID_REQUEST 를 돌려준다`() {
                // given: 따로 준비할 것이 없다

                // when
                val result = mvc.get().uri("/api/mcp/calls?from=2026-12-04T06:00&to=2026-12-04T18:00&size=101").exchange()

                // then
                assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("INVALID_REQUEST")
            }
        }
    }

    private fun insert(
        toolName: String,
        calledAt: LocalDateTime,
        argumentsJson: String,
        resultCode: String,
    ) = mcpCallLogMapper.insertMcpCallLog(
        McpCallLog(mcpCallLogMapper.findNextMcpCallLogId(), toolName, userId, calledAt, argumentsJson, resultCode, null),
    )

    companion object {
        private val AT: LocalDateTime = LocalDateTime.of(2026, 12, 4, 9, 0)

        // 로그인하지 않는 사람이라 비밀번호는 아무 글자다. Oracle 은 빈 글자를 NULL 로 넣는다
        private const val NO_PASSWORD = "-"
    }
}
