package com.minierp.core.master.fixture

import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate

/** 기준정보의 준비 데이터. 테스트마다 필요한 것을 스스로 만들어 넣는다. */
@Component
class MasterFixture(
    private val mapper: MasterFixtureMapper,
) {

    fun 고객(customerName: String = "A사"): Long {
        val customerId = mapper.nextCustomerId()
        mapper.insertCustomer(customerId, customerName)
        return customerId
    }

    fun 완제품(itemCode: String, itemName: String = "사이드 몰딩 LH"): Long = item(itemCode, itemName, "FINISHED", "EA")

    fun 반제품(itemCode: String, itemName: String = "사이드 몰딩 LH 성형품"): Long = item(itemCode, itemName, "SEMI", "EA")

    fun 원자재(itemCode: String, itemName: String = "수지"): Long = item(itemCode, itemName, "RAW", "KG")

    /** 사출 라인 하나와 그 라인의 사출기 한 대를 넣는다. */
    fun 사출기(equipmentCode: String): Long = equipment(equipmentCode, "INJECTION")

    fun 조립기(equipmentCode: String): Long = equipment(equipmentCode, "ASSEMBLY")

    /** 설비 없는 라인 하나. 한 라인에 설비 여러 대를 놓을 때 라인의_설비 와 함께 쓴다. */
    fun 라인(
        lineName: String,
        lineType: String,
    ): Long {
        val lineId = mapper.nextLineId()
        mapper.insertLine(lineId, lineName, lineType)
        return lineId
    }

    fun 라인의_설비(
        lineId: Long,
        equipmentCode: String,
    ): Long {
        val equipmentId = mapper.nextEquipmentId()
        mapper.insertEquipment(equipmentId, lineId, equipmentCode)
        return equipmentId
    }

    /** 사출 금형. 그 성형품을 한 사이클에 cavityCount 개 찍는다. */
    fun 금형(
        moldCode: String,
        itemId: Long,
        cavityCount: Long = 2,
        expectedYield: String = "0.98",
        inMaintenance: Boolean = false,
    ): Long = mold(moldCode, "INJECTION_MOLD", itemId, cavityCount, expectedYield, inMaintenance)

    /** 조립의 받침대. 금형과 같은 테이블에 들어가고 한 사이클에 하나를 조립한다. */
    fun 받침대(
        moldCode: String,
        itemId: Long,
        expectedYield: String = "1",
    ): Long = mold(moldCode, "ASSEMBLY_JIG", itemId, 1, expectedYield, false)

    fun 금형을_올릴_수_있다(
        moldId: Long,
        equipmentId: Long,
        cycleTimeSec: String = "45",
    ) {
        mapper.insertMoldEquipment(moldId, equipmentId, BigDecimal(cycleTimeSec))
    }

    /** 상위 품목 하나에 하위 품목이 qtyPer 개 들어간다. */
    fun 자재명세(
        parentItemId: Long,
        childItemId: Long,
        qtyPer: Long = 1,
    ) {
        mapper.insertBom(parentItemId, childItemId, qtyPer)
    }

    /**
     * from 부터 to 까지의 날짜를 근무 달력에 넣는다. 토요일과 일요일은 쉬는 날로 넣는다.
     * 실제 운영은 주 7일이다. 시험은 쉬는 날을 건너뛰는 규칙을 보이려고 주말을 쉬는 날로 둔다.
     */
    fun 근무_달력(
        from: LocalDate,
        to: LocalDate,
    ) {
        generateSequence(from) { it.plusDays(1) }
            .takeWhile { !it.isAfter(to) }
            .forEach { mapper.insertWorkCalendar(it, it.dayOfWeek !in WEEKEND) }
    }

    fun 쉬는_날(workDate: LocalDate) {
        mapper.updateToDayOff(workDate)
    }

    /** 주간(06 ~ 18시)과 야간(18시 ~ 다음 날 06시)의 두 교대를 넣고 그 번호를 주간, 야간의 순서로 돌려준다. */
    fun 교대(): Pair<Long, Long> {
        val dayShiftId = mapper.nextShiftId()
        val nightShiftId = mapper.nextShiftId()
        mapper.insertShift(dayShiftId, "주간", "06:00", "18:00")
        mapper.insertShift(nightShiftId, "야간", "18:00", "06:00")
        return dayShiftId to nightShiftId
    }

    /** 그 이름의 교대를 지운다. 교대 테이블이 하루를 다 덮지 않는 경우를 만든다. */
    fun 교대를_지운다(shiftName: String) {
        mapper.deleteShiftByName(shiftName)
    }

    /** 불량 유형. 검사가 불량을 기록할 때 가리킨다. */
    fun 불량_유형(
        code: String,
        name: String = code,
        isStartupScrap: Boolean = false,
    ) {
        mapper.insertDefectType(code, name, isStartupScrap)
    }

    /** 커밋된 계획의 결과와 수주와 기준정보를 모두 지운다. 실제로 커밋하는 테스트의 뒤에 쓴다. 가리키는 쪽부터 지운다. */
    fun 계획과_기준정보를_지운다() {
        mapper.deleteProductionResults()
        mapper.deleteDefectRecords()
        mapper.deleteCycleLogs()
        mapper.deleteEquipmentStatusLogs()
        mapper.deleteStockMovements()
        mapper.deleteMaterialCharges()
        mapper.deleteMaterialLots()
        mapper.deleteWorkOrders()
        mapper.deleteProductionOrders()
        mapper.deleteStockReservations()
        mapper.deleteStockBalances()
        mapper.deleteShipments()
        mapper.deleteSalesOrderLines()
        mapper.deleteSalesOrders()
        mapper.deleteMoldEquipments()
        mapper.deleteMolds()
        mapper.deleteEquipments()
        mapper.deleteLines()
        mapper.deleteBoms()
        mapper.deleteWorkCalendars()
        mapper.deleteDefectTypes()
        mapper.deleteShifts()
        mapper.deleteItems()
        mapper.deleteCustomers()
    }

    /** 커밋된 수주와 기준정보를 지운다. 롤백으로 되돌릴 수 없는 테스트(여러 스레드가 따로 커밋하는 것)의 뒤에 쓴다. */
    fun 수주와_기준정보를_지운다() {
        mapper.deleteSalesOrderLines()
        mapper.deleteSalesOrders()
        mapper.deleteItems()
        mapper.deleteCustomers()
    }

    private fun equipment(
        equipmentCode: String,
        lineType: String,
    ): Long {
        val lineId = mapper.nextLineId()
        mapper.insertLine(lineId, "$equipmentCode 의 라인", lineType)
        val equipmentId = mapper.nextEquipmentId()
        mapper.insertEquipment(equipmentId, lineId, equipmentCode)
        return equipmentId
    }

    private fun mold(
        moldCode: String,
        moldType: String,
        itemId: Long,
        cavityCount: Long,
        expectedYield: String,
        inMaintenance: Boolean,
    ): Long {
        val moldId = mapper.nextMoldId()
        val status = if (inMaintenance) "MAINTENANCE" else "AVAILABLE"
        mapper.insertMold(moldId, moldCode, moldType, status, itemId, cavityCount, BigDecimal(expectedYield))
        return moldId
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

    companion object {
        private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    }
}
