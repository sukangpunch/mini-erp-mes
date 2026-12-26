package com.minierp.core.mcp.calllog.service

import com.minierp.core.global.config.ClockConfig
import com.minierp.core.global.exception.BusinessException
import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.mcp.calllog.domain.McpCallLog
import com.minierp.core.mcp.calllog.mapper.McpCallLogMapper
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDateTime

class McpCallLogServiceUnitTest {

    private val mcpCallLogMapper = mockk<McpCallLogMapper>()
    private val clock = Clock.fixed(NOW.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE)
    private val mcpCallLogService = McpCallLogService(mcpCallLogMapper, clock)

    @Nested
    @DisplayName("record - 호출 하나를 남긴다")
    inner class Record {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `새 번호와 지금의 게임 시각으로 넘긴 값과 결과 코드를 남긴다`() {
                // given
                every { mcpCallLogMapper.findNextMcpCallLogId() } returns 7L
                every { mcpCallLogMapper.insertMcpCallLog(any()) } just runs

                // when
                val log = mcpCallLogService.record("get_stock", 3L, """{"itemCode":"F-LH"}""", "OK")

                // then
                val expected = McpCallLog(7L, "get_stock", 3L, NOW, """{"itemCode":"F-LH"}""", "OK", null)
                assertThat(log).isEqualTo(expected)
                verify { mcpCallLogMapper.insertMcpCallLog(expected) }
            }

            @Test
            fun `변경 도구의 호출이면 다룬 변경안 번호도 남긴다`() {
                // given
                every { mcpCallLogMapper.findNextMcpCallLogId() } returns 8L
                every { mcpCallLogMapper.insertMcpCallLog(any()) } just runs

                // when
                val log = mcpCallLogService.record("execute_change", 3L, """{"changeRequestId":7}""", "CHANGE_REQUEST_FAILED", 7L)

                // then
                assertThat(log.changeRequestId).isEqualTo(7L)
                assertThat(log.resultCode).isEqualTo("CHANGE_REQUEST_FAILED")
            }
        }
    }

    @Nested
    @DisplayName("recordInTransaction - 변경 도구의 트랜잭션 안에서 호출 하나를 남긴다")
    inner class RecordInTransaction {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `record 와 같은 줄을 남긴다`() {
                // given: 따로 커밋하지 않고 변경과 함께 커밋되는지는 ChangeToolsTest 가 본다
                every { mcpCallLogMapper.findNextMcpCallLogId() } returns 9L
                every { mcpCallLogMapper.insertMcpCallLog(any()) } just runs

                // when
                val log = mcpCallLogService.recordInTransaction("execute_change", 3L, """{"changeRequestId":7}""", "OK", 7L)

                // then
                assertThat(log).isEqualTo(McpCallLog(9L, "execute_change", 3L, NOW, """{"changeRequestId":7}""", "OK", 7L))
            }
        }
    }

    @Nested
    @DisplayName("getPage - 게임 시각의 구간에서 호출 기록의 한 쪽을 본다")
    inner class GetPage {

        @Nested
        @DisplayName("성공")
        inner class Success {

            @Test
            fun `쪽 번호와 크기로 건너뛸 수를 정하고 전체 수를 함께 돌려준다`() {
                // given: 둘째 쪽(크기 2)이면 앞의 둘을 건너뛴다
                val log = McpCallLog(1L, "get_stock", 3L, NOW, "{}", "OK", null)
                every { mcpCallLogMapper.findMcpCallLogs(FROM, TO, "get_stock", 2L, 2) } returns listOf(log)
                every { mcpCallLogMapper.countMcpCallLogs(FROM, TO, "get_stock") } returns 3L

                // when
                val page = mcpCallLogService.getPage(FROM, TO, "get_stock", 1, 2)

                // then
                assertThat(page.items.map { it.mcpCallLogId }).containsExactly(1L)
                assertThat(page.page).isEqualTo(1)
                assertThat(page.size).isEqualTo(2)
                assertThat(page.total).isEqualTo(3L)
            }
        }

        @Nested
        @DisplayName("실패")
        inner class Failure {

            @Test
            fun `구간의 끝이 시작보다 뒤가 아니면 INVALID_REQUEST 로 거부하고 읽지 않는다`() {
                // given: 시작과 끝이 같다

                // when & then
                assertThatThrownBy { mcpCallLogService.getPage(FROM, FROM, null, 0, 20) }
                    .isInstanceOf(BusinessException::class.java)
                    .extracting("errorCode").isEqualTo(INVALID_REQUEST)
                verify(exactly = 0) { mcpCallLogMapper.findMcpCallLogs(any(), any(), any(), any(), any()) }
            }
        }
    }

    companion object {
        private val NOW: LocalDateTime = LocalDateTime.of(2026, 11, 23, 9, 0)
        private val FROM: LocalDateTime = LocalDateTime.of(2026, 11, 23, 0, 0)
        private val TO: LocalDateTime = LocalDateTime.of(2026, 11, 24, 0, 0)
    }
}
