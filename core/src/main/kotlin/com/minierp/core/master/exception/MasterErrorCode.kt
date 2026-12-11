package com.minierp.core.master.exception

import com.minierp.core.global.exception.ErrorCode
import org.springframework.http.HttpStatus

/** 기준정보의 오류 코드. 코드로 찾는 설비와 품목이 없을 때 쓴다. */
enum class MasterErrorCode(
    override val status: HttpStatus,
    override val code: String,
    override val message: String,
) : ErrorCode {
    EQUIPMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "EQUIPMENT_NOT_FOUND", "설비를 찾을 수 없습니다"),
    ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "품목을 찾을 수 없습니다"),
}
