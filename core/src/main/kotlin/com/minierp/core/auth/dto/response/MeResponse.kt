package com.minierp.core.auth.dto.response

import com.minierp.core.auth.domain.AppUser

/** 비밀번호의 해시는 내보내지 않는다. 역할은 아직 없다(APV-07). */
data class MeResponse(
    val userId: Long,
    val loginId: String,
    val displayName: String,
) {
    companion object {
        fun from(user: AppUser) = MeResponse(user.userId, user.loginId, user.displayName)
    }
}
