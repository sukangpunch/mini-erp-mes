package com.minierp.core.mcp.fixture

import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Mapper

/** 호출 기록과 부르는 사람을 치우는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface McpCallerFixtureMapper {

    @Delete("DELETE FROM mcp_call_log WHERE user_id = #{userId}")
    fun deleteCallLogs(userId: Long)

    @Delete("DELETE FROM app_user WHERE user_id = #{userId}")
    fun deleteUser(userId: Long)
}
