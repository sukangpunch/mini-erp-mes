package com.minierp.core.global.exception

import com.minierp.core.global.exception.CommonErrorCode.INVALID_REQUEST
import com.minierp.core.global.exception.CommonErrorCode.UNREADABLE_REQUEST
import com.minierp.core.global.response.ErrorResponse
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

/** 예외를 오류 응답으로 바꾼다. 컨트롤러는 예외를 잡지 않는다. */
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException::class)
    fun handleBusiness(exception: BusinessException): ResponseEntity<ErrorResponse> =
        respond(exception.errorCode, exception.details)

    /** 요청 본문의 검증(@Valid)에서 걸린 것. 어느 칸이 왜 틀렸는지를 details 에 담는다. */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleInvalidBody(exception: MethodArgumentNotValidException): ResponseEntity<ErrorResponse> =
        respond(
            INVALID_REQUEST,
            exception.bindingResult.fieldErrors.map { "${it.field}: ${it.defaultMessage}" }.sorted(),
        )

    /** 주소의 값이나 쿼리 파라미터의 검증에서 걸린 것. 어느 파라미터가 왜 틀렸는지를 details 에 담는다. */
    @ExceptionHandler(HandlerMethodValidationException::class)
    fun handleInvalidParameter(exception: HandlerMethodValidationException): ResponseEntity<ErrorResponse> =
        respond(
            INVALID_REQUEST,
            exception.parameterValidationResults.flatMap { result ->
                result.resolvableErrors.map { "${result.methodParameter.parameterName}: ${it.defaultMessage}" }
            }.sorted(),
        )

    /** 숫자여야 하는 파라미터에 글자가 온 것처럼, 값을 타입으로 바꾸지 못한 것. */
    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(exception: MethodArgumentTypeMismatchException): ResponseEntity<ErrorResponse> =
        respond(INVALID_REQUEST, listOf("${exception.name}: 값의 모양이 올바르지 않습니다"))

    /** 꼭 있어야 하는 파라미터가 없는 것. */
    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingParameter(exception: MissingServletRequestParameterException): ResponseEntity<ErrorResponse> =
        respond(INVALID_REQUEST, listOf("${exception.parameterName}: 꼭 있어야 합니다"))

    /** JSON 이 깨졌거나, 날짜의 모양이 틀렸거나, 꼭 있어야 하는 칸이 없어 요청을 만들지 못한 것. */
    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(exception: HttpMessageNotReadableException): ResponseEntity<ErrorResponse> =
        respond(UNREADABLE_REQUEST)

    private fun respond(
        errorCode: ErrorCode,
        details: List<String> = emptyList(),
    ) = ResponseEntity.status(errorCode.status).body(ErrorResponse.of(errorCode, details))
}
