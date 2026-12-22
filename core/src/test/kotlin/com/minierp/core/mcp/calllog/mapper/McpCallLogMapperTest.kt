package com.minierp.core.mcp.calllog.mapper

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.mapper.AppUserMapper
import com.minierp.core.foundation.support.TestcontainersConfiguration
import com.minierp.core.mcp.calllog.domain.McpCallLog
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/** 호출 기록 매퍼의 SQL 을 실제 Oracle 에서 확인한다. 넣은 줄은 테스트가 끝날 때 되돌아간다. */
@Import(TestcontainersConfiguration::class)
@SpringBootTest
@Transactional
class McpCallLogMapperTest {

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
    @DisplayName("findNextMcpCallLogId - 기록 번호를 시퀀스에서 받는다")
    inner class FindNextMcpCallLogId {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `한 트랜잭션에서 부를 때마다 더 큰 번호를 받는다`() {
                // given: 사이에 다른 문장 없이 두 번 부른다. MyBatis 의 캐시가 앞의 번호를 돌려주면 안 된다

                // when
                val first = mcpCallLogMapper.findNextMcpCallLogId()
                val second = mcpCallLogMapper.findNextMcpCallLogId()

                // then
                assertThat(second).isGreaterThan(first)
            }
        }
    }

    @Nested
    @DisplayName("insertMcpCallLog - 호출 하나를 넣는다")
    inner class InsertMcpCallLog {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `넣은 줄을 구간으로 읽으면 같은 내용이다`() {
                // given
                val log = log("list_work_orders", AT, """{"workDate":"2026-11-24"}""")

                // when
                mcpCallLogMapper.insertMcpCallLog(log)

                // then
                assertThat(mcpCallLogMapper.findMcpCallLogs(AT, AT.plusMinutes(1), null, 0, 10)).containsExactly(log)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `넘긴 값이 JSON 이 아니면 넣지 못한다`() {
                // given
                val log = log("list_work_orders", AT, "workDate=2026-11-24")

                // when & then
                assertThatThrownBy { mcpCallLogMapper.insertMcpCallLog(log) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("CK_MCP_CALL_LOG_ARGUMENTS_JSON")
            }

            @Test
            fun `없는 사용자의 호출은 넣지 못한다`() {
                // given
                val log = log("list_work_orders", AT, "{}").copy(userId = userId + 1_000_000)

                // when & then
                assertThatThrownBy { mcpCallLogMapper.insertMcpCallLog(log) }
                    .isInstanceOf(DataIntegrityViolationException::class.java)
                    .hasMessageContaining("FK_MCP_CALL_LOG_APP_USER")
            }
        }
    }

    @Nested
    @DisplayName("findMcpCallLogs - 게임 시각의 구간에서 최근에 부른 것부터 한 쪽을 읽는다")
    inner class FindMcpCallLogs {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간의 시작은 넣고 끝은 빼며 최근에 부른 것부터 돌려준다`() {
                // given: 구간의 시작, 가운데, 끝에 하나씩 부른다
                val start = insert("list_equipment", AT)
                val middle = insert("get_stock", AT.plusMinutes(30))
                insert("get_stock", AT.plusHours(1))

                // when
                val logs = mcpCallLogMapper.findMcpCallLogs(AT, AT.plusHours(1), null, 0, 10)

                // then
                assertThat(logs).containsExactly(middle, start)
            }

            @Test
            fun `도구 이름을 주면 그 도구의 호출만 돌려준다`() {
                // given
                insert("list_equipment", AT)
                val stock = insert("get_stock", AT.plusMinutes(1))

                // when
                val logs = mcpCallLogMapper.findMcpCallLogs(AT, AT.plusHours(1), "get_stock", 0, 10)

                // then
                assertThat(logs).containsExactly(stock)
            }

            @Test
            fun `같은 시각에 부른 것은 나중에 넣은 것이 먼저이고 쪽을 나눠 읽는다`() {
                // given: 같은 시각의 호출 셋
                val first = insert("get_stock", AT)
                val second = insert("get_stock", AT)
                val third = insert("get_stock", AT)

                // when
                val firstPage = mcpCallLogMapper.findMcpCallLogs(AT, AT.plusHours(1), null, 0, 2)
                val secondPage = mcpCallLogMapper.findMcpCallLogs(AT, AT.plusHours(1), null, 2, 2)

                // then
                assertThat(firstPage).containsExactly(third, second)
                assertThat(secondPage).containsExactly(first)
            }

            @Test
            fun `구간에 호출이 없으면 빈 목록이다`() {
                // given
                insert("get_stock", AT)

                // when
                val logs = mcpCallLogMapper.findMcpCallLogs(AT.plusDays(1), AT.plusDays(2), null, 0, 10)

                // then
                assertThat(logs).isEmpty()
            }
        }
    }

    @Nested
    @DisplayName("countMcpCallLogs - 게임 시각의 구간에서 부른 수를 센다")
    inner class CountMcpCallLogs {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `구간과 도구 이름에 맞는 호출만 센다`() {
                // given
                insert("list_equipment", AT)
                insert("get_stock", AT.plusMinutes(1))
                insert("get_stock", AT.plusHours(1))

                // when
                val all = mcpCallLogMapper.countMcpCallLogs(AT, AT.plusHours(1), null)
                val stock = mcpCallLogMapper.countMcpCallLogs(AT, AT.plusHours(1), "get_stock")

                // then
                assertThat(all).isEqualTo(2)
                assertThat(stock).isEqualTo(1)
            }
        }
    }

    private fun insert(
        toolName: String,
        calledAt: LocalDateTime,
    ): McpCallLog = log(toolName, calledAt, "{}").also { mcpCallLogMapper.insertMcpCallLog(it) }

    private fun log(
        toolName: String,
        calledAt: LocalDateTime,
        argumentsJson: String,
    ) = McpCallLog(mcpCallLogMapper.findNextMcpCallLogId(), toolName, userId, calledAt, argumentsJson, "OK", null)

    companion object {
        private val AT: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)

        // 로그인하지 않는 사람이라 비밀번호는 아무 글자다. Oracle 은 빈 글자를 NULL 로 넣는다
        private const val NO_PASSWORD = "-"
    }
}
