import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { getShipments } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import { ErrorMessage } from '../components/ErrorMessage'
import { formatDateTime } from '../components/format'
import { Pager } from '../components/Pager'

const PAGE_SIZE = 20
/** 06:00 과 18:00 의 출하가 줄을 더하므로 가끔 다시 읽는다(INV-05) */
const REFRESH_MS = 5_000

export function ShipmentList() {
  const [page, setPage] = useState(0)
  const shipments = useQuery({
    queryKey: queryKeys.shipments(page),
    queryFn: () => getShipments(page, PAGE_SIZE),
    refetchInterval: REFRESH_MS,
    placeholderData: keepPreviousData,
  })

  return (
    <section className="flex flex-col gap-3 rounded border bg-white p-4">
      <h2 className="font-semibold">출하 목록</h2>
      <ErrorMessage error={shipments.error} />
      {shipments.isPending && <p className="text-sm text-slate-500">불러오는 중</p>}
      {shipments.data && shipments.data.items.length === 0 && <p className="text-sm text-slate-500">아직 보낸 것이 없습니다</p>}
      {shipments.data && shipments.data.items.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b text-slate-500">
              <tr>
                <th className="py-1 pr-4">출하번호</th>
                <th className="py-1 pr-4">수주 / 줄</th>
                <th className="py-1 pr-4">품목</th>
                <th className="py-1 pr-4 text-right">수량</th>
                <th className="py-1 pr-4">보낸 시각</th>
              </tr>
            </thead>
            <tbody>
              {shipments.data.items.map((shipment) => (
                <tr key={shipment.shipmentNo} className="border-b last:border-0">
                  <td className="py-1 pr-4 font-mono">{shipment.shipmentNo}</td>
                  <td className="py-1 pr-4 font-mono">{`${shipment.orderNo} / ${shipment.lineNo}`}</td>
                  <td className="py-1 pr-4" title={shipment.itemCode}>{shipment.itemName}</td>
                  <td className="py-1 pr-4 text-right">{shipment.qty}</td>
                  <td className="py-1 pr-4 font-mono">{formatDateTime(shipment.shippedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {shipments.data && (
        <Pager
          page={shipments.data.page}
          size={PAGE_SIZE}
          total={shipments.data.total}
          loading={shipments.isPlaceholderData}
          onChange={setPage}
        />
      )}
    </section>
  )
}
