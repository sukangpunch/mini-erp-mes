package com.minierp.core.auth.dto.response

import com.minierp.core.auth.dto.internal.AccessTokenDto
import java.time.Instant

data class AgentTokenResponse(
    /** 에이전트에게만 넘긴다. /mcp 만 부를 수 있고 승인은 못 한다(AUTH-08) */
    val accessToken: String,
    /** 요청의 Authorization 머리글에 이 말과 함께 싣는다 */
    val tokenType: String,
    /** 실제 시각(UTC). 1시간 뒤다(AUTH-09) */
    val expiresAt: Instant,
) {
    companion object {
        private const val BEARER = "Bearer"

        fun from(token: AccessTokenDto) = AgentTokenResponse(token.accessToken, BEARER, token.expiresAt)
    }
}
