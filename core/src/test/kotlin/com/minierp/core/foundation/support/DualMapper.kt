package com.minierp.core.foundation.support

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select

/** MyBatis가 DB까지 닿는지 확인하는 테스트 전용 매퍼. */
@Mapper
interface DualMapper {

    @Select("SELECT 1 FROM dual")
    fun selectOne(): Int

    @Select("SELECT version_full FROM product_component_version WHERE ROWNUM = 1")
    fun selectDatabaseVersion(): String
}
