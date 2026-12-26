package com.minierp.core.auth.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class AuthErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    /** 아이디가 없을 때와 비밀번호가 틀렸을 때를 가리지 않는다. 어느 아이디가 있는지 밖에서 알 수 없게 한다(AUTH-05) */
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "로그인 아이디나 비밀번호가 맞지 않습니다"),

    /** JWT 가 없거나, 서명이 틀렸거나, 만료됐다. 보안 필터가 컨트롤러에 닿기 전에 돌려준다 */
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "로그인이 필요합니다"),
    TOKEN_NOT_ALLOWED(HttpStatus.FORBIDDEN, "TOKEN_NOT_ALLOWED", "이 토큰으로는 부를 수 없는 주소입니다"),

    /** JWT 는 맞지만 그 사용자가 없어졌다 */
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "사용자를 찾을 수 없습니다"),
}
