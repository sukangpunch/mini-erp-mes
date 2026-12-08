import { getJson, postJson, postJsonWithStatus } from './client'
import type {
  Customer,
  GameClock,
  Item,
  ItemType,
  Page,
  RegisterSalesOrder,
  SalesOrder,
  SalesOrderSummary,
  WorkOrderSummary,
} from './types'

export const getGameClock = () => getJson<GameClock>('/api/game-clock')
export const startGameClock = () => postJson<GameClock>('/api/game-clock/start')
export const stopGameClock = () => postJson<GameClock>('/api/game-clock/stop')

export const getItems = (type: ItemType) => getJson<Item[]>(`/api/master/items?type=${type}`)
export const getCustomers = () => getJson<Customer[]>('/api/master/customers')

export const getSalesOrders = (page: number, size: number) =>
  getJson<Page<SalesOrderSummary>>(`/api/erp/sales-orders?page=${page}&size=${size}`)
/** created 가 거짓이면 같은 고객의 같은 발주번호가 같은 내용으로 다시 와서 core 가 이미 있는 수주를 돌려준 것이다(200) */
export async function registerSalesOrder(order: RegisterSalesOrder): Promise<{ order: SalesOrder; created: boolean }> {
  const { status, body } = await postJsonWithStatus<SalesOrder>('/api/erp/sales-orders', order)
  return { order: body, created: status === 201 }
}

export const getWorkOrders = (page: number, size: number) =>
  getJson<Page<WorkOrderSummary>>(`/api/mes/work-orders?page=${page}&size=${size}`)
