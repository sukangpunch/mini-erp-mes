// core 의 응답과 요청의 모양. 지금은 손으로 쓴다. API 가 늘면 core 의 OpenAPI 에서 만든다(web/CLAUDE.md 의 나중에 정할 것).
// 시각은 core 가 보내는 그대로의 글자다. 한국 시간이고 시간대 표시가 없다("2026-11-26T06:00:00").

/** core 의 모든 오류 응답 */
export type ErrorBody = {
  code: string
  message: string
  details: string[]
}

export type GameClock = {
  gameTime: string
  paused: boolean
  speed: number
}

/** 이 환경에서 처음 상태로 되돌리기를 쓸 수 있는가. 배속 60의 시험 서버에서만 켠다(RST-01) */
export type ResetStatus = {
  enabled: boolean
}

/** 카드를 띄우는 것은 PLAN 과 SHIPMENT 뿐이다 */
export type JobType = 'PLAN' | 'SHIFT_CLOSE' | 'SHIPMENT'

/** 계획한 수주 줄. reservedQty 는 재고에서 잡은 것, makeQty 는 새로 만들 것이다 */
export type PlannedLine = {
  orderNo: string
  lineNo: number
  itemCode: string
  orderQty: number
  reservedQty: number
  makeQty: number
  readyDate: string
  lateDays: number
}

/** 계획하지 못한 줄이나 보내지 못한 줄과 그 이유 */
export type ProblemLine = {
  orderNo: string
  lineNo: number
  code: string
  message: string
}

export type ShippedLine = {
  orderNo: string
  lineNo: number
  shipmentNo: string
  qty: number
}

export type ShortLine = {
  orderNo: string
  lineNo: number
  shortQty: number
}

/** 확인하면 설비로 갈 작업지시. orderNo 와 lineNo 로 계획한 줄 아래에 묶는다 */
export type ConfirmationWorkOrder = {
  orderNo: string
  lineNo: number
  equipmentCode: string
  workOrderNo: string
  moldCode: string
  itemCode: string
  plannedQty: number
  plannedStartAt: string
  plannedEndAt: string
}

/** 확인을 기다리는 일의 카드. core 를 다시 켜면 줄의 목록은 비고 message 와 workOrders 만 남는다 */
export type Confirmation = {
  jobType: JobType
  dueAt: string
  message: string | null
  planned: PlannedLine[]
  skipped: ProblemLine[]
  shipped: ShippedLine[]
  short: ShortLine[]
  failed: ProblemLine[]
  workOrders: ConfirmationWorkOrder[]
}

export type ItemType = 'RAW' | 'SEMI' | 'FINISHED'

export type Item = {
  itemCode: string
  itemName: string
  itemType: ItemType
}

/** 재고 표의 한 줄. 장부 그대로이고 쓸 수 있는 수 = 현재고 - 예약 */
export type ProductStock = {
  itemCode: string
  itemName: string
  itemType: ItemType
  onHandQty: number
  reservedQty: number
  availableQty: number
}

export type ShipmentSummary = {
  shipmentNo: string
  orderNo: string
  lineNo: number
  itemCode: string
  itemName: string
  qty: number
  shippedAt: string
}

export type Customer = {
  customerId: number
  customerName: string
}

export type Page<T> = {
  items: T[]
  /** 0 부터 센 쪽 번호 */
  page: number
  size: number
  total: number
}

export type SalesOrderSummary = {
  orderNo: string
  customerId: number
  customerName: string
  customerPoNo: string | null
  orderedAt: string
  lineCount: number
}

export type OrderLineStatus = 'OPEN' | 'PLANNED' | 'SHIPPED' | 'CANCELLED'

export type SalesOrder = {
  orderNo: string
  customerId: number
  customerName: string
  customerPoNo: string | null
  orderedAt: string
  lines: {
    lineNo: number
    itemCode: string
    itemName: string
    orderQty: number
    dueDate: string
    status: OrderLineStatus
  }[]
}

/** created 가 거짓이면 같은 고객의 같은 발주번호가 같은 내용으로 다시 와서 core 가 이미 있는 수주를 돌려준 것이다 */
export type RegisteredSalesOrder = {
  order: SalesOrder
  created: boolean
}

/** 주문한 시각(orderedAt)은 보내지 않는다. core 가 게임 시계로 채운다 */
export type RegisterSalesOrder = {
  customerId: number
  customerPoNo: string | null
  lines: {
    itemCode: string
    orderQty: number
    dueDate: string
  }[]
}

export type WorkOrderStatus = 'RELEASED' | 'RUNNING' | 'CLOSED' | 'CANCELLED'

export type WorkOrderSummary = {
  workOrderNo: string
  equipmentCode: string
  moldCode: string
  itemCode: string
  workDate: string
  plannedQty: number
  plannedStartAt: string
  plannedEndAt: string
  status: WorkOrderStatus
}

// 아래는 공장 화면이 SSE(/api/stream)로 받는 이벤트의 본문이다(ontology/contracts.md 의 SSE 절)

export type EquipmentStatus = 'RUNNING' | 'IDLE' | 'SETUP' | 'DOWN' | 'OFF'

export type LineType = 'INJECTION' | 'ASSEMBLY'

/** 설비 한 대의 지금 상태. 상태 기록이 없는 설비는 status, since, reason 이 null 이다 */
export type EquipmentState = {
  code: string
  status: EquipmentStatus | null
  since: string | null
  reason: string | null
}

export type LineSnapshot = {
  name: string
  type: LineType
  equipment: EquipmentState[]
}

/** 설비 한 대가 지금 하는 작업지시의 진척. 숫자는 DB 의 생산실적 그대로다(SCR-06) */
export type WorkProgress = {
  workOrderNo: string
  itemCode: string
  producedQty: number
  plannedQty: number
  cycleCount: number
}

/** 설비 한 대의 진척. 보일 작업지시가 없으면 work 가 null 이다(SCR-07) */
export type EquipmentProgress = {
  code: string
  work: WorkProgress | null
}

/** equipment.snapshot. 붙자마자 한 번 온다. lines 는 라인 순서, equipment 와 progress 는 설비 코드 순서다 */
export type EquipmentSnapshot = {
  lines: LineSnapshot[]
  progress: EquipmentProgress[]
}

/** equipment.progress. 매분 실적을 다시 센 직후 설비 전부가 코드 순서로 온다(SCR-06-1) */
export type ProgressSummary = {
  equipment: EquipmentProgress[]
}
