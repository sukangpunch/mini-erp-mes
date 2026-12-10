package com.minierp.core.flow.dto.response

/** 이 환경에서 처음 상태로 되돌리기를 쓸 수 있는가. 웹은 이것으로 버튼을 보일지 정한다(RST-07). */
data class ResetStatusResponse(
    val enabled: Boolean,
) {
    companion object {
        fun of(enabled: Boolean): ResetStatusResponse = ResetStatusResponse(enabled)
    }
}
