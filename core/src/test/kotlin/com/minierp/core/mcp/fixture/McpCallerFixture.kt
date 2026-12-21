package com.minierp.core.mcp.fixture

import com.minierp.core.auth.domain.AppUser
import com.minierp.core.auth.mapper.AppUserMapper
import org.springframework.stereotype.Component

/**
 * MCP 도구를 부르는 사람. 호출 기록이 사용자를 가리키므로(외래키) 도구의 통합 테스트는 실제 사용자로 부른다.
 * 도구의 통합 테스트는 커밋하므로 끝난 뒤 그 사람의 호출 기록과 함께 지운다.
 */
@Component
class McpCallerFixture(
    private val appUserMapper: AppUserMapper,
    private val mcpCallerFixtureMapper: McpCallerFixtureMapper,
) {

    fun 부르는_사람을_넣는다(): AppUser {
        val userId = appUserMapper.findNextAppUserId()
        val user = AppUser(userId, "mcp-test-$userId", NO_PASSWORD, "MCP 시험")
        appUserMapper.insertAppUser(user)
        return user
    }

    fun 부르는_사람과_호출_기록을_지운다(userId: Long) {
        mcpCallerFixtureMapper.deleteCallLogs(userId)
        mcpCallerFixtureMapper.deleteUser(userId)
    }

    companion object {
        // JWT 로만 부르는 사람이라 비밀번호는 아무 글자다. Oracle 은 빈 글자를 NULL 로 넣는다
        private const val NO_PASSWORD = "-"
    }
}
