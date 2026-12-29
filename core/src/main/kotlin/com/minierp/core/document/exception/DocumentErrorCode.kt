package com.minierp.core.document.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 문서 검색의 오류 코드. */
enum class DocumentErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    /** 보낸 원문 가운데 하나라도 틀리면 아무것도 바꾸지 않는다(DOC-11). details 에 틀린 곳을 모두 담는다 */
    DOCUMENT_SOURCE_INVALID(HttpStatus.UNPROCESSABLE_ENTITY, "DOCUMENT_SOURCE_INVALID", "원문이 올바르지 않습니다"),

    /** 임베딩 서버에 닿지 못했다. 넣기는 아무것도 바꾸지 않았다(DOC-05, DOC-09) */
    EMBEDDING_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "EMBEDDING_UNAVAILABLE", "임베딩 서버에 닿지 못해 문서 검색을 지금 쓸 수 없습니다"),
}
