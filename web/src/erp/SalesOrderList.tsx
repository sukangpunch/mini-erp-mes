import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { getSalesOrders } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import { ErrorMessage } from '../components/ErrorMessage'
import { formatDateTime } from '../components/format'
import { Pager } from '../components/Pager'

const PAGE_SIZE = 20
/** 시뮬레이터의 수요 생성도 수주를 넣으므로 가끔 다시 읽는다 */
const REFRESH_MS = 5_000

export function SalesOrderList() {
  const [page, setPage] = useState(0)
  const orders = useQuery({
    queryKey: queryKeys.salesOrders(page),
    queryFn: () => getSalesOrders(page, PAGE_SIZE),
    refetchInterval: REFRESH_MS,
    placeholderData: keepPreviousData,
  })

  return (
    <section className="flex flex-col gap-3 rounded border bg-white p-4">
      <h2 className="font-semibold">수주 목록</h2>
      <ErrorMessage error={orders.error} />
      {orders.isPending && <p className="text-sm text-slate-500">불러오는 중</p>}
      {orders.data && orders.data.items.length === 0 && <p className="text-sm text-slate-500">수주가 없습니다</p>}
      {orders.data && orders.data.items.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b text-slate-500">
              <tr>
                <th className="py-1 pr-4">수주번호</th>
                <th className="py-1 pr-4">고객</th>
                <th className="py-1 pr-4">고객 발주번호</th>
                <th className="py-1 pr-4">주문한 시각</th>
                <th className="py-1 pr-4 text-right">줄 수</th>
              </tr>
            </thead>
            <tbody>
              {orders.data.items.map((order) => (
                <tr key={order.orderNo} className="border-b last:border-0">
                  <td className="py-1 pr-4 font-mono">{order.orderNo}</td>
                  <td className="py-1 pr-4">{order.customerName}</td>
                  <td className="py-1 pr-4">{order.customerPoNo ?? '-'}</td>
                  <td className="py-1 pr-4 font-mono">{formatDateTime(order.orderedAt)}</td>
                  <td className="py-1 pr-4 text-right">{order.lineCount}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {orders.data && (
        // 표시는 지금 보이는 행의 쪽(응답의 page)으로 하고, 다음 쪽을 읽는 동안은 넘기기를 잠근다
        <Pager
          page={orders.data.page}
          size={PAGE_SIZE}
          total={orders.data.total}
          loading={orders.isPlaceholderData}
          onChange={setPage}
        />
      )}
    </section>
  )
}
