package com.minierp.core.auth.infrastructure

import com.minierp.core.auth.exception.AuthErrorCode.UNAUTHENTICATED
import com.minierp.core.global.response.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import tools.jackson.databind.json.JsonMapper

/**
 * JWT 가 없거나 틀린 요청에 다른 API 와 같은 모양의 오류(ErrorResponse)를 돌려준다.
 * 보안 필터는 컨트롤러보다 앞이라 GlobalExceptionHandler 가 닿지 않는다.
 */
class JsonAuthenticationEntryPoint(
    private val jsonMapper: JsonMapper,
) : AuthenticationEntryPoint {

    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authException: AuthenticationException,
    ) {
        response.status = UNAUTHENTICATED.status.value()
        // RFC 6750: 어떤 방식으로 로그인해야 하는지 알린다. 원인의 글은 내보내지 않는다
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, BEARER)
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        jsonMapper.writeValue(response.outputStream, ErrorResponse.of(UNAUTHENTICATED))
    }

    companion object {
        private const val BEARER = "Bearer"
    }
}
