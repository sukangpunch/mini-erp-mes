package com.minierp.core.master.fixture

import org.apache.ibatis.annotations.Delete
import org.apache.ibatis.annotations.Insert
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Options
import org.apache.ibatis.annotations.Select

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

    @Delete("DELETE FROM sales_order_line")
    fun deleteSalesOrderLines()

    @Delete("DELETE FROM sales_order")
    fun deleteSalesOrders()

    @Delete("DELETE FROM item")
    fun deleteItems()

    @Delete("DELETE FROM customer")
    fun deleteCustomers()
}
