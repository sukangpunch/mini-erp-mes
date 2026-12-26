package com.minierp.core.mcp.support

import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * 변경 도구의 몸통과 성공한 호출의 기록을 한 트랜잭션으로 돌린다. 기록이 실패하면 변경도 되돌아간다(2026-12-25에 사용자가 정함).
 * 기록 장치(McpCallAuditAspect) 안의 메서드로 두면 @Transactional 이 걸리지 않아 클래스를 나눴다.
 */
@Component
class ChangeToolTransaction {

    @Transactional
    fun <T> run(block: () -> T): T = block()
}
