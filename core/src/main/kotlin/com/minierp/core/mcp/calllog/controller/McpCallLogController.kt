package com.minierp.core.mcp.calllog.controller

import com.minierp.core.mcp.calllog.dto.response.McpCallLogPageResponse
import com.minierp.core.mcp.calllog.service.McpCallLogService
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDateTime

@RestController
@RequestMapping("/api/mcp/calls")
class McpCallLogController(
    private val mcpCallLogService: McpCallLogService,
) {

    /** 게임 시각의 구간(from 포함, to 미포함)에서 최근에 부른 것부터 한 쪽. */
    @GetMapping
    fun getPage(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) from: LocalDateTime,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) to: LocalDateTime,
        @RequestParam(required = false) toolName: String?,
        @RequestParam(defaultValue = "0") @Min(value = 0, message = "0 이상이어야 합니다") page: Int,
        @RequestParam(defaultValue = "20")
        @Min(value = 1, message = "1 이상이어야 합니다")
        @Max(value = MAX_PAGE_SIZE, message = "{value} 이하여야 합니다")
        size: Int,
    ): McpCallLogPageResponse = mcpCallLogService.getPage(from, to, toolName, page, size)

    companion object {
        private const val MAX_PAGE_SIZE = 100L
    }
}
