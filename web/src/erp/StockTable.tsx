import { useQuery } from '@tanstack/react-query'
import { getStock } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import type { ItemType } from '../api/types'
import { ErrorMessage } from '../components/ErrorMessage'

/** 생산 입고와 출하가 재고를 바꾸므로 가끔 다시 읽는다(INV-05) */
const REFRESH_MS = 5_000

const TYPE_LABEL: Record<ItemType, string> = {
  FINISHED: '완제품',
  SEMI: '성형품',
  RAW: '원자재',
}

export function StockTable() {
  const stock = useQuery({
    queryKey: queryKeys.stock,
    queryFn: getStock,
    refetchInterval: REFRESH_MS,
  })

  return (
    <section className="flex flex-col gap-3 rounded border bg-white p-4">
      <h2 className="font-semibold">재고</h2>
      <p className="text-xs text-slate-500">쓸 수 있는 수 = 현재고 - 예약. 만드는 중인 것은 들어오기 전까지 넣지 않습니다</p>
      <ErrorMessage error={stock.error} />
      {stock.isPending && <p className="text-sm text-slate-500">불러오는 중</p>}
      {stock.data && stock.data.length === 0 && <p className="text-sm text-slate-500">품목이 없습니다</p>}
      {stock.data && stock.data.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b text-slate-500">
              <tr>
                <th className="py-1 pr-4">품목</th>
                <th className="py-1 pr-4">이름</th>
                <th className="py-1 pr-4">종류</th>
                <th className="py-1 pr-4 text-right">현재고</th>
                <th className="py-1 pr-4 text-right">예약</th>
                <th className="py-1 pr-4 text-right">쓸 수 있는 수</th>
              </tr>
            </thead>
            <tbody>
              {stock.data.map((row) => (
                <tr key={row.itemCode} className="border-b last:border-0">
                  <td className="py-1 pr-4 font-mono">{row.itemCode}</td>
                  <td className="py-1 pr-4">{row.itemName}</td>
                  <td className="py-1 pr-4">{TYPE_LABEL[row.itemType]}</td>
                  <td className="py-1 pr-4 text-right">{row.onHandQty}</td>
                  <td className="py-1 pr-4 text-right">{row.reservedQty}</td>
                  <td className="py-1 pr-4 text-right font-semibold">{row.availableQty}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
