package com.minierp.core.master.fixture

import org.springframework.stereotype.Component

/** 기준정보의 준비 데이터. 테스트마다 필요한 것을 스스로 만들어 넣는다. */
@Component
class MasterFixture(
    private val mapper: MasterFixtureMapper,
) {

    fun `고객`(customerName: String = "A사"): Long {
        val customerId = mapper.nextCustomerId()
        mapper.insertCustomer(customerId, customerName)
        return customerId
    }

    fun `완제품`(itemCode: String, itemName: String = "사이드 몰딩 LH"): Long = item(itemCode, itemName, "FINISHED", "EA")

    fun `반제품`(itemCode: String, itemName: String = "사이드 몰딩 LH 성형품"): Long = item(itemCode, itemName, "SEMI", "EA")

    fun `원자재`(itemCode: String, itemName: String = "수지"): Long = item(itemCode, itemName, "RAW", "KG")

    /** 커밋된 수주와 기준정보를 지운다. 롤백으로 되돌릴 수 없는 테스트(여러 스레드가 따로 커밋하는 것)의 뒤에 쓴다. */
    fun `수주와 기준정보를 지운다`() {
        mapper.deleteSalesOrderLines()
        mapper.deleteSalesOrders()
        mapper.deleteItems()
        mapper.deleteCustomers()
    }

    private fun item(
        itemCode: String,
        itemName: String,
        itemType: String,
        unit: String,
    ): Long {
        val itemId = mapper.nextItemId()
        mapper.insertItem(itemId, itemCode, itemName, itemType, unit)
        return itemId
    }
}
