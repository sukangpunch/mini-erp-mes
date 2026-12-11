// 같은 데이터를 여러 화면이 읽을 때 같은 열쇠를 쓰도록 한곳에 둔다
export const queryKeys = {
  gameClock: ['game-clock'] as const,
  confirmation: ['game-clock', 'confirmation'] as const,
  resetStatus: ['reset'] as const,
  items: (type: string) => ['items', type] as const,
  customers: ['customers'] as const,
  salesOrders: (page: number) => ['sales-orders', page] as const,
  allSalesOrders: ['sales-orders'] as const,
  stock: ['stock'] as const,
  shipments: (page: number) => ['shipments', page] as const,
  workOrders: (page: number) => ['work-orders', page] as const,
}
