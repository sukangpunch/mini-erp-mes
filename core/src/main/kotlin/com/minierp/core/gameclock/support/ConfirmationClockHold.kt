package com.minierp.core.gameclock.support

import com.minierp.core.gameclock.exception.GameClockErrorCode.CONFIRMATION_WAITING
import com.minierp.core.gameclock.service.ScheduledJobRunService
import com.minierp.core.global.exception.BusinessException
import org.springframework.stereotype.Component

/** 계획이나 출하의 카드가 확인을 기다리는 동안 시계를 붙잡는다. 확인이 시계를 켜고, 변경안이 끝나도 켜지 않는다(CNF-01, APV-10). */
@Component
class ConfirmationClockHold(
    private val scheduledJobRunService: ScheduledJobRunService,
) : ClockHold {

    override fun heldBy(): BusinessException? = scheduledJobRunService.findWaiting()?.let { BusinessException(CONFIRMATION_WAITING) }
}
