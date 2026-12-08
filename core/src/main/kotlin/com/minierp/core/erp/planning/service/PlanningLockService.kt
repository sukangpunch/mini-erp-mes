package com.minierp.core.erp.planning.service

import com.minierp.core.global.exception.BusinessException
import com.minierp.core.erp.planning.exception.PlanningErrorCode.ALREADY_RUNNING
import com.minierp.core.erp.planning.mapper.PlanningLockMapper
import org.springframework.dao.CannotAcquireLockException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

/** 계획을 한 번에 하나만 돌게 한다. */
@Service
class PlanningLockService(
    private val planningLockMapper: PlanningLockMapper,
) {

    /**
     * 계획의 열쇠를 잡는다. 부른 쪽의 트랜잭션이 끝날 때까지 쥐고 있고, 다른 계획이 쥐고 있으면 기다리지 않고 업무 예외를 던진다.
     */
    // 잠금은 트랜잭션이 끝나면 풀린다. 여기서 새로 열면 돌아가자마자 풀리므로, 부른 쪽에 트랜잭션이 없으면 실패하게 한다
    @Transactional(propagation = Propagation.MANDATORY)
    fun acquire() {
        val lock = try {
            planningLockMapper.findForUpdateNowait()
        } catch (e: CannotAcquireLockException) {
            // ORA-00054 만 "이미 실행 중"이다. 교착 같은 다른 잠금 오류는 그대로 올린다
            throw BusinessException(ALREADY_RUNNING).apply { initCause(e) }
        }
        // 줄이 없으면 잠글 것이 없어 아무도 막지 못한다. 잡은 것으로 치지 않는다
        checkNotNull(lock) { "planning_lock 에 열쇠의 줄이 없다. 스키마 파일(V7)이 넣은 줄이 지워졌다" }
    }
}
