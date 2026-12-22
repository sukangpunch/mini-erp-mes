package com.minierp.core.flow.fixture

import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param
import org.apache.ibatis.annotations.Select

/** 초기화가 무엇을 비우고 무엇을 남겼는지 세려고 쓰는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface ResetFixtureMapper {

    /** 스키마의 테이블 이름 전부. 소문자다. */
    @Select("SELECT LOWER(ut.table_name) FROM user_tables ut ORDER BY ut.table_name")
    fun findTableNames(): List<String>

    // 테이블 이름은 바인드 변수로 넣을 수 없다. 위의 조회가 돌려준 이름만 넣는다
    @Select("SELECT COUNT(*) FROM \${tableName}")
    fun count(
        @Param("tableName") tableName: String,
    ): Long

    /** 그 작업지시를 같은 설비의 같은 날로 두는 거절된 변경안 하나. 변경안의 매퍼가 생기기 전이라 여기서 넣는다 */
    @Insert(
        """
        INSERT INTO change_request (change_request_id, work_order_id, status, to_equipment_id, to_work_date,
                                    from_equipment_id, from_work_date, from_start_at, from_end_at,
                                    preview_start_at, preview_end_at, preview_json, reason, proposed_by, proposed_at,
                                    decided_by, decided_at)
        SELECT seq_change_request.NEXTVAL, wo.work_order_id, 'REJECTED', wo.equipment_id, wo.work_date,
               wo.equipment_id, wo.work_date, wo.planned_start_at, wo.planned_end_at,
               wo.planned_start_at, wo.planned_end_at, '{}', '시험', #{userId}, wo.planned_start_at,
               #{userId}, wo.planned_start_at
        FROM work_order wo
        WHERE wo.work_order_id = #{workOrderId}
        """,
    )
    fun insertRejectedChangeRequest(
        @Param("workOrderId") workOrderId: Long,
        @Param("userId") userId: Long,
    )
}
