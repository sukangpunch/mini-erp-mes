package com.minierp.core.flow.mapper

import org.apache.ibatis.annotations.Mapper

/**
 * 시험 서버를 처음 상태로 되돌리는 SQL(RST-02). 여러 업무의 테이블을 한 번에 비우므로 업무마다 나누지 않고 여기에 모은다.
 * 어느 테이블을 비우고 남기는지는 ResetMapperTest 가 스키마의 테이블 전부와 맞춰 본다.
 */
@Mapper
interface ResetMapper {

    /** 기준정보 12개와 계획 잠금의 줄을 남기고 거래와 시계의 테이블을 모두 비운다. */
    fun deleteTransactionTables()
}
