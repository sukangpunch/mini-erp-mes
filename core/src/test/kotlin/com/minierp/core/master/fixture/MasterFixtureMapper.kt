package com.minierp.core.master.fixture

import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select
import org.apache.ibatis.annotations.Update
import java.math.BigDecimal
import java.time.LocalDate

/** 준비 데이터를 넣는 테스트 전용 매퍼. 실제 매퍼의 SQL 은 XML 에 쓴다. */
@Mapper
interface MasterFixtureMapper {

    @Select("SELECT seq_customer.NEXTVAL FROM dual")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun nextCustomerId(): Long

    @Insert("INSERT INTO customer (customer_id, customer_name) VALUES (#{customerId}, #{customerName})")
    fun insertCustomer(
        customerId: Long,
        customerName: String,
    )

    @Select("SELECT seq_item.NEXTVAL FROM dual")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun nextItemId(): Long

    @Insert(
        """
        INSERT INTO item (item_id, item_code, item_name, item_type, unit)
        VALUES (#{itemId}, #{itemCode}, #{itemName}, #{itemType}, #{unit})
        """,
    )
    fun insertItem(
        itemId: Long,
        itemCode: String,
        itemName: String,
        itemType: String,
        unit: String,
    )

    @Select("SELECT seq_line.NEXTVAL FROM dual")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun nextLineId(): Long

    @Insert("INSERT INTO line (line_id, line_name, line_type) VALUES (#{lineId}, #{lineName}, #{lineType})")
    fun insertLine(
        lineId: Long,
        lineName: String,
        lineType: String,
    )

    @Select("SELECT seq_equipment.NEXTVAL FROM dual")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun nextEquipmentId(): Long

    @Insert(
        """
        INSERT INTO equipment (equipment_id, line_id, equipment_code, equipment_name)
        VALUES (#{equipmentId}, #{lineId}, #{equipmentCode}, #{equipmentCode})
        """,
    )
    fun insertEquipment(
        equipmentId: Long,
        lineId: Long,
        equipmentCode: String,
    )

    @Select("SELECT seq_mold.NEXTVAL FROM dual")
    @Options(flushCache = Options.FlushCachePolicy.TRUE)
    fun nextMoldId(): Long

    @Insert(
        """
        INSERT INTO mold (mold_id, mold_code, mold_type, status, item_id, cavity_count, expected_yield)
        VALUES (#{moldId}, #{moldCode}, #{moldType}, #{status}, #{itemId}, #{cavityCount}, #{expectedYield})
        """,
    )
    fun insertMold(
        moldId: Long,
        moldCode: String,
        moldType: String,
        status: String,
        itemId: Long,
        cavityCount: Long,
        expectedYield: BigDecimal,
    )

    @Insert(
        """
        INSERT INTO mold_equipment (mold_id, equipment_id, std_cycle_time_sec)
        VALUES (#{moldId}, #{equipmentId}, #{stdCycleTimeSec})
        """,
    )
    fun insertMoldEquipment(
        moldId: Long,
        equipmentId: Long,
        stdCycleTimeSec: BigDecimal,
    )

    @Insert("INSERT INTO bom (parent_item_id, child_item_id, qty_per) VALUES (#{parentItemId}, #{childItemId}, #{qtyPer})")
    fun insertBom(
        parentItemId: Long,
        childItemId: Long,
        qtyPer: Long,
    )

    @Insert("INSERT INTO work_calendar (work_date, is_working_day) VALUES (#{workDate}, #{isWorkingDay})")
    fun insertWorkCalendar(
        workDate: LocalDate,
        isWorkingDay: Boolean,
    )

    @Update("UPDATE work_calendar SET is_working_day = FALSE WHERE work_date = #{workDate}")
    fun updateToDayOff(workDate: LocalDate)

    @Delete("DELETE FROM work_order")
    fun deleteWorkOrders()

    @Delete("DELETE FROM production_order")
    fun deleteProductionOrders()

    @Delete("DELETE FROM stock_reservation")
    fun deleteStockReservations()

    @Delete("DELETE FROM stock_balance")
    fun deleteStockBalances()

    @Delete("DELETE FROM mold_equipment")
    fun deleteMoldEquipments()

    @Delete("DELETE FROM mold")
    fun deleteMolds()

    @Delete("DELETE FROM equipment")
    fun deleteEquipments()

    @Delete("DELETE FROM line")
    fun deleteLines()

    @Delete("DELETE FROM bom")
    fun deleteBoms()

    @Delete("DELETE FROM work_calendar")
    fun deleteWorkCalendars()

    @Delete("DELETE FROM sales_order_line")
    fun deleteSalesOrderLines()

    @Delete("DELETE FROM sales_order")
    fun deleteSalesOrders()

    @Delete("DELETE FROM item")
    fun deleteItems()

    @Delete("DELETE FROM customer")
    fun deleteCustomers()
}
