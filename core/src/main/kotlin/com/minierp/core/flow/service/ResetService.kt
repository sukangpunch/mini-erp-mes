package com.minierp.core.flow.service

import com.minierp.core.flow.mapper.ResetMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** 시험 서버를 처음 상태로 되돌린다(RST-02). 비우는 테이블은 한 트랜잭션에서 함께 비거나 하나도 비지 않는다. */
@Service
class ResetService(
    private val resetMapper: ResetMapper,
) {

    @Transactional
    fun deleteTransactionTables() = resetMapper.deleteTransactionTables()
}
