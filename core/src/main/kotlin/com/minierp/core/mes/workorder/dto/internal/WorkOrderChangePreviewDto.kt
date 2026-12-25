package com.minierp.core.mes.workorder.dto.internal

import java.time.LocalDate

/**
 * 작업지시를 옮겼을 때의 계산. 실행하지 않고 보여 주기만 한다.
 *
 * @param waitingAssemblies 사출을 옮겨 성형품을 기다리게 되는 조립(WOC-03). 조립을 옮기면 비어 있다
 * @param setupAddedWorkOrders 원래 설비와 옮겨 간 설비에서 계획에 없던 셋업이 생기는 작업지시(WOC-11)
 * @param dueAtRisk 옮긴 뒤 수주 줄의 납기를 넘길 수 있는가. 사출은 옮긴 날의 다음 근무일, 조립은 옮긴 날을 납기와 견준다
 */
data class WorkOrderChangePreviewDto(
    val workOrderId: Long,
    val workOrderNo: String,
    val from: WorkOrderPlaceDto,
    val to: WorkOrderPlaceDto,
    val needsSetup: Boolean,
    val waitingAssemblies: List<WaitingAssemblyDto>,
    val setupAddedWorkOrders: List<SetupAddedDto>,
    val orderNo: String,
    val lineNo: Long,
    val dueDate: LocalDate,
    val dueAtRisk: Boolean,
)
