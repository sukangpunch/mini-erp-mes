package com.minierp.core.document.controller

import com.minierp.core.document.dto.request.DocumentSyncRequest
import com.minierp.core.document.dto.response.DocumentSyncResponse
import com.minierp.core.document.facade.DocumentSyncFacade
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 보내기 스크립트(core/db/document-sources/)가 원문 전부를 보내 문서를 맞춘다(DOC-02). 원문은 core 이미지에 싣지 않는다.
 * 문서를 바꾸고 지우는 일이라 사람용 로그인이 필요하다.
 */
@RestController
@RequestMapping("/api/document/documents")
class DocumentController(
    private val documentSyncFacade: DocumentSyncFacade,
) {

    @PutMapping
    fun sync(
        @Valid @RequestBody request: DocumentSyncRequest,
    ): DocumentSyncResponse = DocumentSyncResponse.from(documentSyncFacade.sync(checkNotNull(request.documents).map { it.toDto() }))
}
