package com.minierp.core.auth.domain

import com.minierp.core.global.domain.MirrorsTable

/** 로그인하는 사람. 역할은 아직 나누지 않는다(APV-07). */
@MirrorsTable("app_user")
data class AppUser(
    val userId: Long,
    val loginId: String,
    /** BCrypt 로 만든 값. 비밀번호를 그대로 적지 않는다 */
    val passwordHash: String,
    val displayName: String,
)
