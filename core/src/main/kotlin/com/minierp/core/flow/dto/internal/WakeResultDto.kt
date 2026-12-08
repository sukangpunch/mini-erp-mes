package com.minierp.core.flow.dto.internal

import com.minierp.core.gameclock.dto.internal.DueJobDto
import java.time.LocalDateTime

/**
 * 경비원이 한 번 깨어나 한 일. 저장하지 않고 돌려주기만 한다. 경계의 일은 scheduled_job_run 에 남는다.
 *
 * @param ran 끝낸 경계의 일. 돈 순서다
 * @param failed 실패해 깨움을 멈춘 경계의 일. 없으면 null 이다(CLK-08)
 * @param recalculatedMinute 매분 실적을 마지막으로 돌린 게임의 분. 다음 깨움에 넘긴다(CLK-07)
 * @param waiting 사람의 확인을 기다리는 경계의 일. 없으면 null 이다(CNF-01)
 */
data class WakeResultDto(
    val ran: List<DueJobDto>,
    val failed: DueJobDto?,
    val recalculatedMinute: LocalDateTime?,
    val waiting: DueJobDto? = null,
)
