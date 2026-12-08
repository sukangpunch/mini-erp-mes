package com.minierp.core.erp.planning.fixture

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select

/** 계획이 남긴 생산오더와 작업지시를 테스트가 확인하려고 읽는 테스트 전용 매퍼. */
@Mapper
interface PlanningFixtureMapper {

    @Select(
        """
        SELECT po.production_order_no, so.order_no, sol.line_no, i.item_code, po.required_qty, po.planned_qty, po.status,
               pi.item_code AS parent_item_code
        FROM production_order po
        JOIN sales_order_line sol ON sol.sales_order_line_id = po.sales_order_line_id
        JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
        JOIN item i ON i.item_id = po.item_id
        LEFT JOIN production_order pp ON pp.production_order_id = po.parent_production_order_id
        LEFT JOIN item pi ON pi.item_id = pp.item_id
        ORDER BY so.order_no, sol.line_no, i.item_code
        """,
    )
    fun findProductionOrders(): List<ProductionOrderRow>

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
