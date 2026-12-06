import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { getWorkOrders } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import type { WorkOrderStatus } from '../api/types'
import { ErrorMessage } from '../components/ErrorMessage'
import { formatDateTime } from '../components/format'
import { Pager } from '../components/Pager'

const PAGE_SIZE = 20
/** 하루 한 번의 계획이 작업지시를 만들고, 실적 계산이 상태를 바꾼다. 둘 다 게임 시각에 맞춰 일어나므로 자주 읽는다 */
const REFRESH_MS = 5_000

const STATUS_LABEL: Record<WorkOrderStatus, string> = {
  RELEASED: '내려감',
  RUNNING: '진행 중',
  CLOSED: '끝남',
  CANCELLED: '취소',
}

export function WorkOrderList() {
  const [page, setPage] = useState(0)
  const workOrders = useQuery({
    queryKey: queryKeys.workOrders(page),
    queryFn: () => getWorkOrders(page, PAGE_SIZE),
    refetchInterval: REFRESH_MS,
    placeholderData: keepPreviousData,
  })

  return (
    <section className="flex flex-col gap-3 rounded border bg-white p-4">
      <h2 className="font-semibold">작업지시 목록</h2>
      <ErrorMessage error={workOrders.error} />
      {workOrders.isPending && <p className="text-sm text-slate-500">불러오는 중</p>}
      {workOrders.data && workOrders.data.items.length === 0 && (
        <p className="text-sm text-slate-500">작업지시가 없습니다. 수주를 넣고 공장을 켜면 다음 계획 때 생깁니다</p>
      )}
      {workOrders.data && workOrders.data.items.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b text-slate-500">
              <tr>
                <th className="py-1 pr-4">작업지시</th>
                <th className="py-1 pr-4">설비</th>
                <th className="py-1 pr-4">금형</th>
                <th className="py-1 pr-4">품목</th>
                <th className="py-1 pr-4">작업일</th>
                <th className="py-1 pr-4 text-right">지시 수량</th>
                <th className="py-1 pr-4">시작</th>
                <th className="py-1 pr-4">끝</th>
                <th className="py-1 pr-4">상태</th>
              </tr>
            </thead>
            <tbody>
              {workOrders.data.items.map((workOrder) => (
                <tr key={workOrder.workOrderNo} className="border-b last:border-0">
                  <td className="py-1 pr-4 font-mono">{workOrder.workOrderNo}</td>
                  <td className="py-1 pr-4">{workOrder.equipmentCode}</td>
                  <td className="py-1 pr-4">{workOrder.moldCode}</td>
                  <td className="py-1 pr-4">{workOrder.itemCode}</td>
                  <td className="py-1 pr-4 font-mono">{workOrder.workDate}</td>
                  <td className="py-1 pr-4 text-right">{workOrder.plannedQty}</td>
                  <td className="py-1 pr-4 font-mono">{formatDateTime(workOrder.plannedStartAt)}</td>
                  <td className="py-1 pr-4 font-mono">{formatDateTime(workOrder.plannedEndAt)}</td>
                  <td className="py-1 pr-4">{STATUS_LABEL[workOrder.status]}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {workOrders.data && (
        // 표시는 지금 보이는 행의 쪽(응답의 page)으로 하고, 다음 쪽을 읽는 동안은 넘기기를 잠근다
        <Pager
          page={workOrders.data.page}
          size={PAGE_SIZE}
          total={workOrders.data.total}
          loading={workOrders.isPlaceholderData}
          onChange={setPage}
        />
      )}
    </section>
  )
}
