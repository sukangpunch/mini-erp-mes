package com.minierp.core.mcp.support

import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

/** 도구를 부른 사람의 번호. /mcp 는 보안 설정이 JWT 를 검사한 뒤에만 닿고, 사용자 번호는 JWT 의 sub 에 있다. */
fun callerId(): Long? =
    (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)?.token?.subject?.toLongOrNull()
