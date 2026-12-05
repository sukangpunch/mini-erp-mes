package com.minierp.core.gameclock.controller

import com.minierp.core.gameclock.dto.response.GameClockResponse
import com.minierp.core.gameclock.support.GameClock
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 사람이 공장을 켜고 멈춘다(CLK-09). 게임 시계만 멈추고 core 와 시뮬레이터는 켜 둔다. 같은 것을 두 번 불러도 결과가 같다.
 * 시계를 바꾸는 것은 GameClock 뿐이라 서비스를 거치지 않고 부른다. 시계의 줄은 GameClock 이 서비스로 적는다.
 */
@RestController
@RequestMapping("/api/game-clock")
class GameClockController(
    private val gameClock: GameClock,
) {

    @GetMapping
    fun get(): GameClockResponse = GameClockResponse.from(gameClock.status())

    @PostMapping("/start")
    fun start(): GameClockResponse = GameClockResponse.from(gameClock.start())

    @PostMapping("/stop")
    fun stop(): GameClockResponse = GameClockResponse.from(gameClock.stop())
}
