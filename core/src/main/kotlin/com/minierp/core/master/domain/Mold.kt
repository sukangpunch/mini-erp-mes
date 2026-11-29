package com.minierp.core.master.domain

import com.minierp.core.global.domain.MirrorsTable
import java.math.BigDecimal

/** 금형과 조립의 받침대. 품목 하나에 여러 벌일 수 있다. */
@MirrorsTable("mold")
data class Mold(
    val moldId: Long,
    val moldCode: String,
    val moldType: MoldType,
    val status: MoldStatus,
    /** 이 금형이 만드는 품목 */
    val itemId: Long,
    /** 한 사이클에 나오는 개수. 조립은 1 */
    val cavityCount: Long,
    /** 예상 수율. 지시 수량 = 필요 수량 ÷ 수율 */
    val expectedYield: BigDecimal,
)
