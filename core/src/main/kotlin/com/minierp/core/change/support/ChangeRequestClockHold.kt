package com.minierp.core.change.support

import com.minierp.core.change.exception.ChangeRequestErrorCode.CHANGE_REQUEST_WAITING
import com.minierp.core.change.service.ChangeRequestService
import com.minierp.core.gameclock.support.ClockHold
import com.minierp.core.global.exception.BusinessException
import org.springframework.stereotype.Component

/** 기다리는 변경안(등록됨, 승인됨)이 게임 시계를 붙잡는다. 승인과 실행 사이에 작업지시가 시작되지 않게 한다(APV-04, APV-10). */
@Component
class ChangeRequestClockHold(
    private val changeRequestService: ChangeRequestService,
) : ClockHold {

    override fun heldBy(): BusinessException? =
        changeRequestService.findPending()?.let { BusinessException(CHANGE_REQUEST_WAITING, listOf("${it.changeRequestId}")) }
}
