package com.minierp.core.auth.controller

import com.minierp.core.auth.dto.request.LoginRequest
import com.minierp.core.auth.dto.response.AgentTokenResponse
import com.minierp.core.auth.dto.response.LoginResponse
import com.minierp.core.auth.dto.response.MeResponse
import com.minierp.core.auth.service.AuthService
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
) {

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): LoginResponse =
        LoginResponse.from(authService.login(checkNotNull(request.loginId), checkNotNull(request.password)))

    /** 사람용 토큰으로만 닿는다(AUTH-07). 웹이 에이전트에게 말을 걸 때마다 받아 이것만 넘긴다 */
    @PostMapping("/agent-token")
    fun agentToken(@AuthenticationPrincipal jwt: Jwt): AgentTokenResponse =
        AgentTokenResponse.from(authService.issueAgentToken(checkNotNull(jwt.subject).toLong()))

    /** 보안 설정이 JWT 를 검사한 뒤에만 닿는다. 사용자 번호는 JWT 의 sub 에 있다 */
    @GetMapping("/me")
    fun me(@AuthenticationPrincipal jwt: Jwt): MeResponse =
        MeResponse.from(authService.findMe(checkNotNull(jwt.subject).toLong()))
}
