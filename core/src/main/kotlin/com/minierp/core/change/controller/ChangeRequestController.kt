package com.minierp.core.change.controller

import com.minierp.core.change.domain.ChangeRequestStatus
import com.minierp.core.change.dto.response.ChangeRequestResponse
import com.minierp.core.change.service.ChangeRequestService
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/** 사람이 변경안을 보고 승인하거나 거절한다. 에이전트의 도구로는 만들지 않는다(루트의 설계 규칙). 로그인이 필요하다(AUTH-01). */
@RestController
@RequestMapping("/api/change-requests")
class ChangeRequestController(
    private val changeRequestService: ChangeRequestService,
) {

    @GetMapping
    fun getAll(
        @RequestParam(required = false) status: ChangeRequestStatus?,
    ): List<ChangeRequestResponse> = changeRequestService.findAll(status).map(ChangeRequestResponse::from)

    @GetMapping("/{changeRequestId}")
    fun getById(
        @PathVariable changeRequestId: Long,
    ): ChangeRequestResponse = ChangeRequestResponse.from(changeRequestService.getById(changeRequestId))

    // 누가 정했는지는 JWT 의 sub(사용자 번호)에서 꺼낸다(APV-08)
    @PostMapping("/{changeRequestId}/approve")
    fun approve(
        @PathVariable changeRequestId: Long,
        @AuthenticationPrincipal jwt: Jwt,
    ): ChangeRequestResponse = ChangeRequestResponse.from(changeRequestService.approve(changeRequestId, userIdOf(jwt)))

    @PostMapping("/{changeRequestId}/reject")
    fun reject(
        @PathVariable changeRequestId: Long,
        @AuthenticationPrincipal jwt: Jwt,
    ): ChangeRequestResponse = ChangeRequestResponse.from(changeRequestService.reject(changeRequestId, userIdOf(jwt)))

    private fun userIdOf(jwt: Jwt): Long = checkNotNull(jwt.subject).toLong()
}
