package com.minierp.core.mes.workorder.fixture

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select

/** 작업지시를 테스트가 확인하려고 읽는 테스트 전용 매퍼. */
@Mapper
interface WorkOrderFixtureMapper {

    @Select(
        """
        SELECT wo.work_order_no, so.order_no, i.item_code, e.equipment_code, m.mold_code, wo.work_date, wo.seq_no,
               wo.planned_qty, wo.planned_start_at, wo.planned_end_at, wo.status
        FROM work_order wo
        JOIN production_order po ON po.production_order_id = wo.production_order_id
        JOIN sales_order_line sol ON sol.sales_order_line_id = po.sales_order_line_id
        JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
        JOIN item i ON i.item_id = po.item_id
        JOIN equipment e ON e.equipment_id = wo.equipment_id
        JOIN mold m ON m.mold_id = wo.mold_id
        ORDER BY wo.planned_start_at, e.equipment_code
        """,
    )
    fun findWorkOrders(): List<WorkOrderRow>
}
