package com.minierp.core.erp.planning.mapper

import com.minierp.core.erp.planning.domain.PlanningLock
import org.apache.ibatis.annotations.Mapper

@Mapper
interface PlanningLockMapper {

    /**
     * 계획의 열쇠인 줄을 잠근다. 잠금은 부른 쪽의 트랜잭션이 끝날 때 풀린다.
     * 다른 트랜잭션이 잠가 두었으면 기다리지 않고 예외(ORA-00054)가 난다. 줄이 없으면 null 이다.
     */
    fun findForUpdateNowait(): PlanningLock?
}
