package com.minierp.core.flow.controller

import com.minierp.core.flow.dto.response.ResetStatusResponse
import com.minierp.core.flow.facade.ResetFacade
import com.minierp.core.gameclock.dto.response.GameClockResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 배속 60의 시험 서버를 처음 상태로 되돌린다(RST-01). 설정으로 켠 환경에서만 되돌리고, 끈 환경에서는 404 다.
 * 게임 시계를 처음 시각으로 되돌리는 일이라 시계의 주소 아래에 두고, 시계처럼 모듈의 이름을 붙이지 않는다.
 */
@RestController
@RequestMapping("/api/game-clock/reset")
class ResetController(
    private val resetFacade: ResetFacade,
) {

    @GetMapping
    fun get(): ResetStatusResponse = ResetStatusResponse.of(resetFacade.isEnabled())

    @PostMapping
    fun reset(): GameClockResponse = GameClockResponse.from(resetFacade.reset())
}
