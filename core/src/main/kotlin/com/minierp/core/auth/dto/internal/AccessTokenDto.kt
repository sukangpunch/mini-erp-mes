package com.minierp.core.auth.dto.internal

import java.time.Instant

/** 발급한 JWT 와 만료 시각. 만료는 게임 시각이 아니라 실제 시각이다(AUTH-03). */
data class AccessTokenDto(
    val accessToken: String,
    val expiresAt: Instant,
)
