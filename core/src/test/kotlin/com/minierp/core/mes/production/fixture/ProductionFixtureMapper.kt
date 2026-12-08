package com.minierp.core.mes.production.fixture

import com.minierp.core.mes.production.domain.CycleLog
import com.minierp.core.mes.production.domain.EquipmentStatusLog
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import java.time.LocalDate
import java.time.LocalDateTime

/** 설비가 보낸 것처럼 사이클 기록과 불량 기록을 넣고, 계산된 실적을 읽는 테스트 전용 매퍼. */
@Mapper
interface ProductionFixtureMapper {

    @Select(
        """
        SELECT wo.work_order_id, wo.equipment_id
        FROM work_order wo
        JOIN production_order po ON po.production_order_id = wo.production_order_id
        JOIN item i ON i.item_id = po.item_id
        WHERE i.item_code = #{itemCode}
          AND wo.work_date = #{workDate}
        """,
    )
    fun findWorkOrderRef(
        itemCode: String,
        workDate: LocalDate,
    ): WorkOrderRef

    @Select(
        """
        SELECT po.production_order_id
        FROM production_order po
        JOIN item i ON i.item_id = po.item_id
        WHERE i.item_code = #{itemCode}
        ORDER BY po.production_order_id
        FETCH FIRST 1 ROW ONLY
        """,
    )
    fun findProductionOrderId(itemCode: String): Long

    @Select("SELECT NVL(MAX(cl.cycle_seq), 0) FROM cycle_log cl WHERE cl.equipment_id = #{equipmentId}")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun findMaxCycleSeq(equipmentId: Long): Long

    // count 개의 사이클을 from 부터 everySec 초마다 찍힌 것으로 문장 하나로 넣는다. 공정값은 비워 둔다
    @Insert(
        """
        INSERT INTO cycle_log (equipment_id, cycle_seq, work_order_id, occurred_at, cycle_time_sec)
        SELECT #{equipmentId}, #{afterSeq} + LEVEL, #{workOrderId},
               #{from} + NUMTODSINTERVAL((LEVEL - 1) * #{everySec}, 'SECOND'), #{everySec}
        FROM dual
        CONNECT BY LEVEL <= #{count}
        """,
    )
    fun insertCycles(
        equipmentId: Long,
        afterSeq: Long,
        workOrderId: Long,
        from: LocalDateTime,
        everySec: Long,
        count: Long,
    )

    @Select(
        """
        SELECT cl.equipment_id, cl.cycle_seq, cl.work_order_id, cl.occurred_at, cl.cycle_time_sec,
               cl.barrel_temp, cl.mold_temp, cl.hopper_temp, cl.injection_pressure, cl.injection_speed, cl.filling_time_sec, cl.cushion
        FROM cycle_log cl
        WHERE cl.equipment_id = #{equipmentId}
        ORDER BY cl.cycle_seq
        """,
    )
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun findCycleLogs(equipmentId: Long): List<CycleLog>

    @Select(
        """
        SELECT esl.equipment_status_log_id, esl.equipment_id, esl.status_seq, esl.status, esl.started_at, esl.ended_at,
               esl.work_order_id, esl.reason
        FROM equipment_status_log esl
        WHERE esl.equipment_id = #{equipmentId}
        ORDER BY esl.status_seq
        """,
    )
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun findEquipmentStatusLogs(equipmentId: Long): List<EquipmentStatusLog>

    @Select("SELECT NVL(MAX(dr.inspection_seq), 0) FROM defect_record dr WHERE dr.equipment_id = #{equipmentId}")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun findMaxInspectionSeq(equipmentId: Long): Long

    @Insert(
        """
        INSERT INTO defect_record (defect_record_id, equipment_id, inspection_seq, work_order_id, defect_type_code, qty, detected_at)
        VALUES (seq_defect_record.NEXTVAL, #{equipmentId}, #{inspectionSeq}, #{workOrderId}, #{defectTypeCode}, #{qty}, #{detectedAt})
        """,
    )
    fun insertDefect(
        equipmentId: Long,
        inspectionSeq: Long,
        workOrderId: Long,
        defectTypeCode: String,
        qty: Long,
        detectedAt: LocalDateTime,
    )

    @Select(
        """
        SELECT i.item_code, wo.work_date, s.shift_name, pr.cycle_count, pr.produced_qty, pr.defect_qty, pr.good_qty, pr.status
        FROM production_result pr
        JOIN work_order wo ON wo.work_order_id = pr.work_order_id
        JOIN production_order po ON po.production_order_id = wo.production_order_id
        JOIN item i ON i.item_id = po.item_id
        JOIN shift s ON s.shift_id = pr.shift_id
        ORDER BY wo.planned_start_at, s.start_time
        """,
    )
    fun findResults(): List<ResultRow>
}
