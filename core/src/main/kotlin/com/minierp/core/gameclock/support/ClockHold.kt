package com.minierp.core.gameclock.support

import com.minierp.core.global.exception.BusinessException

/**
 * 게임 시계를 붙잡는 손. 붙잡는 동안 사람은 공장을 켜지 못하고, 확인과 경계의 일이 끝나도 시계는 멈춘 채다(APV-10).
 * 시계는 누가 붙잡는지 모른 채 이 약속으로만 묻는다. 붙잡는 쪽(change)이 빈으로 채운다(2026-12-23에 사용자가 정함).
 */
fun interface ClockHold {

    /** 붙잡고 있으면 사람이 공장을 켤 때 던질 오류다(기다리는 변경안의 번호를 담는다). 붙잡지 않으면 null 이다. */
    fun heldBy(): BusinessException?
}
