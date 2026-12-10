package com.minierp.core.flow.fixture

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
}
