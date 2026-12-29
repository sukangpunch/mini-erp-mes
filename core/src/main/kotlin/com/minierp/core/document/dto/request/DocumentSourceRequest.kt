package com.minierp.core.document.dto.request

import com.minierp.core.document.dto.internal.DocumentSourceInputDto
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

/** 원문 하나. path 는 저장소 안의 자리로, 틀린 곳을 알릴 때 쓴다. */
data class DocumentSourceRequest(
    @field:NotBlank
    val path: String?,
    @field:NotNull
    val content: String?,
) {
    fun toDto() = DocumentSourceInputDto(checkNotNull(path), checkNotNull(content))
}
