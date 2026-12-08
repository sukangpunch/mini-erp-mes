package com.minierp.core.flow.controller

import com.minierp.core.flow.dto.response.ConfirmationResponse
import com.minierp.core.flow.facade.ConfirmationFacade
import com.minierp.core.gameclock.dto.response.GameClockResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** 05:00 계획과 06:00, 18:00 출하가 해 둔 것을 웹의 카드로 보고 확인한다(CNF-01, CNF-02). 시계의 일이라 주소는 시계 아래에 둔다. */
@RestController
@RequestMapping("/api/game-clock/confirmation")
class ConfirmationController(
    private val confirmationFacade: ConfirmationFacade,
) {

    // 웹은 시계와 함께 이것을 주기적으로 묻고, 비어 있으면(204) 카드를 띄우지 않는다
    @GetMapping
    fun get(): ResponseEntity<ConfirmationResponse> =
        confirmationFacade.find()?.let { ResponseEntity.ok(ConfirmationResponse.from(it)) } ?: ResponseEntity.noContent().build()

    @PostMapping("/confirm")
    fun confirm(): GameClockResponse = GameClockResponse.from(confirmationFacade.confirm())
}
