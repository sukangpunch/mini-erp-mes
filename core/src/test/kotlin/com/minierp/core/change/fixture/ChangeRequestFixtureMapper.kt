package com.minierp.core.change.fixture

import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Update

/** 변경안을 치우는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface ChangeRequestFixtureMapper {

    @Update("UPDATE mcp_call_log SET change_request_id = NULL WHERE change_request_id IS NOT NULL")
    fun unlinkCallLogs()

    @Delete("DELETE FROM change_request")
    fun deleteChangeRequests()
}
