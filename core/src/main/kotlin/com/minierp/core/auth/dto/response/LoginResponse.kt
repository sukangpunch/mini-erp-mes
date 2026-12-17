package com.minierp.core.auth.dto.response

import com.minierp.core.auth.dto.internal.AccessTokenDto
import java.time.Instant

data class LoginResponse(
    val accessToken: String,
    /** 요청의 Authorization 머리글에 이 말과 함께 싣는다 */
    val tokenType: String,
    /** 실제 시각(UTC). 게임 시각이 아니다(AUTH-03) */
    val expiresAt: Instant,
) {
    companion object {
        private const val BEARER = "Bearer"

        fun from(token: AccessTokenDto) = LoginResponse(token.accessToken, BEARER, token.expiresAt)
    }
}
