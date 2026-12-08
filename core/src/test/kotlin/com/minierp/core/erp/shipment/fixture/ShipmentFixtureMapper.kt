package com.minierp.core.erp.shipment.fixture

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Select

/** 테스트가 출하의 결과를 확인하려고 읽는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface ShipmentFixtureMapper {

    @Select(
        """
        SELECT so.order_no, sol.line_no, sh.shipment_no, sh.qty
        FROM shipment sh
        JOIN sales_order_line sol ON sol.sales_order_line_id = sh.sales_order_line_id
        JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
        ORDER BY sh.shipment_id
        """,
    )
    fun findShipments(): List<ShipmentRow>

    @Select(
        """
        SELECT sol.status
        FROM sales_order_line sol
        JOIN sales_order so ON so.sales_order_id = sol.sales_order_id
        WHERE so.order_no = #{orderNo}
          AND sol.line_no = #{lineNo}
        """,
    )
    fun findLineStatus(
        orderNo: String,
        lineNo: Long,
    ): String
}
