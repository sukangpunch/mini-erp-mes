import { getJson, getJsonOrNull, postJson, postJsonWithStatus } from './client'
import type {
  Confirmation,
  Customer,
  GameClock,
  Item,
  ItemType,
  Page,
  ProductStock,
  RegisterSalesOrder,
  RegisteredSalesOrder,
  ResetStatus,
  SalesOrder,
  SalesOrderSummary,
  ShipmentSummary,
  WorkOrderSummary,
} from './types'

export const getGameClock = () => getJson<GameClock>('/api/game-clock')
export const startGameClock = () => postJson<GameClock>('/api/game-clock/start')
export const stopGameClock = () => postJson<GameClock>('/api/game-clock/stop')
/** 확인을 기다리는 계획이나 출하의 카드. 기다리는 것이 없으면 null 이다(CNF-01) */
export const getConfirmation = () => getJsonOrNull<Confirmation>('/api/game-clock/confirmation')
/** 카드를 확인한다. 계획이면 작업지시 목록이 설비로 가고 시계가 다시 간다(CNF-02) */
export const confirmJob = () => postJson<GameClock>('/api/game-clock/confirmation/confirm')
export const getResetStatus = () => getJson<ResetStatus>('/api/game-clock/reset')
/** 거래와 시계를 비우고 게임 12-01 04:00 에 멈춘 시계를 돌려준다. 끈 환경이면 404 다(RST-01, RST-07) */
export const resetFactory = () => postJson<GameClock>('/api/game-clock/reset')

/** type 이 없으면 모든 품목이다 */
export const getItems = (type?: ItemType) =>
  getJson<Item[]>(type ? `/api/master/items?type=${type}` : '/api/master/items')
export const getCustomers = () => getJson<Customer[]>('/api/master/customers')

export const getSalesOrders = (page: number, size: number) =>
  getJson<Page<SalesOrderSummary>>(`/api/erp/sales-orders?page=${page}&size=${size}`)
/** created 가 거짓이면 같은 고객의 같은 발주번호가 같은 내용으로 다시 와서 core 가 이미 있는 수주를 돌려준 것이다(200) */
export const getStock = () => getJson<ProductStock[]>('/api/erp/stock')

export const getShipments = (page: number, size: number) =>
  getJson<Page<ShipmentSummary>>(`/api/erp/shipments?page=${page}&size=${size}`)

export async function registerSalesOrder(order: RegisterSalesOrder): Promise<RegisteredSalesOrder> {
  const { status, body } = await postJsonWithStatus<SalesOrder>('/api/erp/sales-orders', order)
  return { order: body, created: status === 201 }
}

export const getWorkOrders = (page: number, size: number) =>
  getJson<Page<WorkOrderSummary>>(`/api/mes/work-orders?page=${page}&size=${size}`)
