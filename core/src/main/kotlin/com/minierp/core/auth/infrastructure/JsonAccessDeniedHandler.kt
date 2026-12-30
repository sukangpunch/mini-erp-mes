package com.minierp.core.auth.infrastructure

import com.minierp.core.auth.exception.AuthErrorCode.TOKEN_NOT_ALLOWED
import com.minierp.core.global.response.ErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.web.access.AccessDeniedHandler
import tools.jackson.databind.json.JsonMapper

/**
 * 서명은 맞지만 그 주소에 맞지 않는 토큰(사람용으로 /mcp, 에이전트용으로 승인)에 다른 API 와 같은 모양의 오류를 돌려준다(AUTH-08).
 * 보안 필터는 컨트롤러보다 앞이라 GlobalExceptionHandler 가 닿지 않는다.
 */
class JsonAccessDeniedHandler(
    private val jsonMapper: JsonMapper,
) : AccessDeniedHandler {

    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        accessDeniedException: AccessDeniedException,
    ) {
        response.status = TOKEN_NOT_ALLOWED.status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        jsonMapper.writeValue(response.outputStream, ErrorResponse.of(TOKEN_NOT_ALLOWED))
    }
}
