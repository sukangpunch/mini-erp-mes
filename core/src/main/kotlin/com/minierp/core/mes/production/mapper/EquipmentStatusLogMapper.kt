package com.minierp.core.mes.production.mapper

import com.minierp.core.mes.production.domain.EquipmentStatusLog
import org.apache.ibatis.annotations.Mapper
import java.time.LocalDateTime

@Mapper
interface EquipmentStatusLogMapper {

    fun findNextEquipmentStatusLogId(): Long

    /** 같은 설비, 같은 순번이 없을 때만 넣는다. 넣었으면 1, 이미 있으면 0 이다. 있는 줄은 고치지 않는다(COL-01, COL-02). */
    fun mergeEquipmentStatusLog(equipmentStatusLog: EquipmentStatusLog): Int

    /** 설비와 순번으로 상태 하나. 없으면 null 이다. */
    fun findByStatusSeq(
        equipmentId: Long,
        statusSeq: Long,
    ): EquipmentStatusLog?

    /** 그 설비에서 순번이 바로 뒤인 상태의 시작. 뒤의 상태가 아직 없으면 null 이다(COL-03). */
    fun findStartedAtOfNext(
        equipmentId: Long,
        statusSeq: Long,
    ): LocalDateTime?

    /** 그 설비에서 순번이 바로 앞인 상태의 끝을 고친다. 고친 줄 수(0 또는 1)를 돌려준다(COL-03). */
    fun updateEndedAtOfPrevious(
        equipmentId: Long,
        statusSeq: Long,
        endedAt: LocalDateTime,
    ): Int

    /** 설비마다의 지금 상태. 끝이 비어 있는 상태가 지금이다(COL-03). 상태 기록이 없는 설비는 빠진다. */
    fun findCurrentStatuses(): List<EquipmentStatusLog>

    /** 그 설비의 상태 가운데 [from, to) 에 조금이라도 걸친 것. 순번의 순서다. 끝이 비어 있는 지금 상태도 걸친다. */
    fun findBetween(
        equipmentId: Long,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<EquipmentStatusLog>
}
