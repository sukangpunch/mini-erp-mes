package com.minierp.core.flow.support

import com.minierp.core.flow.dto.internal.ConfirmationDetailDto
import com.minierp.core.gameclock.dto.internal.DueJobDto
import org.springframework.stereotype.Component

/**
 * 확인을 기다리는 경계의 일이 한 것(계획한 줄, 보낸 줄)을 카드에 보이려고 쥐고 있다(CNF-01).
 * 기다린다는 표시는 DB(scheduled_job_run)에 있고, 이것은 카드의 자세한 내용만 맡는다. core 를 다시 켜면 비어 카드에는 요약만 보인다.
 */
@Component
class PendingConfirmation {

    @Volatile
    private var held: ConfirmationDetailDto? = null

    fun hold(detail: ConfirmationDetailDto) {
        held = detail
    }

    /** 쥐고 있는 것이 그 경계의 일의 것이면 돌려준다. */
    fun find(job: DueJobDto): ConfirmationDetailDto? = held?.takeIf { it.job == job }

    fun clear() {
        held = null
    }
}
