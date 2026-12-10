import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { confirmJob, getConfirmation, getItems } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import type { Confirmation, ConfirmationWorkOrder, PlannedLine } from '../api/types'
import { ErrorMessage } from '../components/ErrorMessage'
import { formatDateTime, formatQty } from '../components/format'

/** 시계를 읽는 것과 같은 간격으로 묻는다. 카드가 뜨는 것이 실제 2초까지 늦을 수 있다 */
const CONFIRMATION_REFRESH_MS = 2_000

const JOB_NAMES: Record<Confirmation['jobType'], string> = {
  PLAN: '계획',
  SHIFT_CLOSE: '교대 마감',
  SHIPMENT: '출하',
}

/**
 * 05:00 계획과 06:00, 18:00 출하가 해 둔 것을 보여 주고 확인을 받는다(CNF-01, CNF-02).
 * 기다리는 동안 시계가 멈춰 있으므로 뒤 화면을 덮어 다른 일을 막는다. 버튼은 확인 하나다.
 */
export function ConfirmationCard() {
  const queryClient = useQueryClient()
  const confirmation = useQuery({
    queryKey: queryKeys.confirmation,
    queryFn: getConfirmation,
    refetchInterval: CONFIRMATION_REFRESH_MS,
  })
  const confirm = useMutation({
    mutationFn: confirmJob,
    onSuccess: async (clock) => {
      // 누르기 전에 나간 조회가 늦게 와서 카드를 다시 띄우지 않게 먼저 거둔다
      await queryClient.cancelQueries({ queryKey: queryKeys.confirmation })
      queryClient.setQueryData(queryKeys.confirmation, null)
      queryClient.setQueryData(queryKeys.gameClock, clock)
    },
  })

  // 카드는 품목 코드만 담는다. 무엇을 만드는지 읽히도록 기준정보에서 이름을 찾아 붙인다
  const hasCard = Boolean(confirmation.data)
  const finishedItems = useQuery({
    queryKey: queryKeys.items('FINISHED'),
    queryFn: () => getItems('FINISHED'),
    enabled: hasCard,
    staleTime: Infinity,
  })
  const semiItems = useQuery({
    queryKey: queryKeys.items('SEMI'),
    queryFn: () => getItems('SEMI'),
    enabled: hasCard,
    staleTime: Infinity,
  })

  const card = confirmation.data
  if (!card) return null

  const itemNames = new Map(
    [...(finishedItems.data ?? []), ...(semiItems.data ?? [])].map((item) => [item.itemCode, item.itemName]),
  )
  const nameItem = (itemCode: string) => {
    const itemName = itemNames.get(itemCode)
    return itemName ? `${itemCode} ${itemName}` : itemCode
  }

  const title = `${formatDateTime(card.dueAt).slice(5)} ${JOB_NAMES[card.jobType]} 확인`
  const plannedKeys = new Set(card.planned.map(lineKey))
  const otherWorkOrders = card.workOrders.filter((workOrder) => !plannedKeys.has(lineKey(workOrder)))
  const hasLines = card.planned.length + card.skipped.length + card.shipped.length + card.short.length + card.failed.length > 0

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4">
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="confirmation-title"
        className="flex max-h-[85vh] w-full max-w-2xl flex-col gap-3 rounded bg-white p-5 shadow-xl"
      >
        <h2 id="confirmation-title" className="text-lg font-semibold">
          {title}
        </h2>
        <p className="text-sm text-slate-600">확인할 때까지 공장 시계는 멈춰 있습니다.</p>

        <div className="flex flex-col gap-4 overflow-y-auto text-sm">
          {/* core 를 다시 켜면 줄의 목록은 사라지고 남긴 말만 있다 */}
          {!hasLines && card.message && <p>{card.message}</p>}

          {card.planned.length > 0 && (
            <ul aria-label="계획한 줄" className="flex flex-col gap-2">
              {card.planned.map((line) => (
                <PlannedLineItem
                  key={lineKey(line)}
                  line={line}
                  nameItem={nameItem}
                  workOrders={card.workOrders.filter((workOrder) => lineKey(workOrder) === lineKey(line))}
                />
              ))}
            </ul>
          )}

          {card.skipped.length > 0 && (
            <ProblemList label="계획하지 못한 줄" lines={card.skipped} />
          )}

          {otherWorkOrders.length > 0 && (
            <div>
              <h3 className="font-medium">이어서 가는 작업지시</h3>
              <WorkOrderTable label="이어서 가는 작업지시" workOrders={otherWorkOrders} nameItem={nameItem} withOrder />
            </div>
          )}

          {card.shipped.length > 0 && (
            <ul aria-label="보낸 줄">
              {card.shipped.map((line) => (
                <li key={lineKey(line)}>{`${line.orderNo} 줄 ${line.lineNo} ${formatQty(line.qty)}개 보냄 (${line.shipmentNo})`}</li>
              ))}
            </ul>
          )}

          {card.short.length > 0 && (
            <ul aria-label="모자란 줄" className="text-amber-800">
              {card.short.map((line) => (
                <li key={lineKey(line)}>{`${line.orderNo} 줄 ${line.lineNo} ${formatQty(line.shortQty)}개 모자라 못 보냄`}</li>
              ))}
            </ul>
          )}

          {card.failed.length > 0 && <ProblemList label="보내지 못한 줄" lines={card.failed} />}
        </div>

        <ErrorMessage error={confirm.error} />
        <div className="flex justify-end">
          <button
            type="button"
            className="rounded bg-slate-900 px-5 py-1.5 text-sm text-white disabled:opacity-50"
            disabled={confirm.isPending}
            onClick={() => confirm.mutate()}
          >
            확인
          </button>
        </div>
      </section>
    </div>
  )
}

function PlannedLineItem({
  line,
  workOrders,
  nameItem,
}: {
  line: PlannedLine
  workOrders: ConfirmationWorkOrder[]
  nameItem: (itemCode: string) => string
}) {
  const name = `${line.orderNo} 줄 ${line.lineNo}`
  const lateness = line.lateDays > 0 ? ` (${line.lateDays}일 늦음)` : ' (납기 맞춤)'
  return (
    <li aria-label={name} className="flex flex-col gap-1 rounded border p-2">
      <p className="font-medium">{`${name} · ${nameItem(line.itemCode)}`}</p>
      <p>
        {`주문 ${formatQty(line.orderQty)}개 = 재고에서 예약 ${formatQty(line.reservedQty)}개 + 새로 만들 것 ${formatQty(line.makeQty)}개`}
      </p>
      <p className={line.lateDays > 0 ? 'text-amber-800' : 'text-slate-600'}>{`준비되는 날 ${line.readyDate}${lateness}`}</p>
      {workOrders.length > 0 && <WorkOrderTable label={`${name}의 작업지시`} workOrders={workOrders} nameItem={nameItem} />}
    </li>
  )
}

/** 확인하면 설비로 갈 작업지시. 사출과 조립이 시작 순서로 놓여 만드는 차례가 보인다 */
function WorkOrderTable({
  label,
  workOrders,
  nameItem,
  withOrder = false,
}: {
  label: string
  workOrders: ConfirmationWorkOrder[]
  nameItem: (itemCode: string) => string
  withOrder?: boolean
}) {
  const sorted = [...workOrders].sort((a, b) => a.plannedStartAt.localeCompare(b.plannedStartAt))
  const headers = [...(withOrder ? ['주문'] : []), '설비', '금형 / 받침대', '만드는 것', '수량', '시작', '끝']
  return (
    <table aria-label={label} className="w-full text-left text-xs">
      <thead className="text-slate-500">
        <tr>
          {headers.map((header) => (
            <th key={header} scope="col" className="py-0.5 pr-2 font-normal">
              {header}
            </th>
          ))}
        </tr>
      </thead>
      <tbody className="font-mono">
        {sorted.map((workOrder) => (
          <tr key={workOrder.workOrderNo} className="border-t">
            {withOrder && <td className="py-0.5 pr-2">{`${workOrder.orderNo} 줄 ${workOrder.lineNo}`}</td>}
            <td className="py-0.5 pr-2">{workOrder.equipmentCode}</td>
            <td className="py-0.5 pr-2">{workOrder.moldCode}</td>
            <td className="py-0.5 pr-2">{nameItem(workOrder.itemCode)}</td>
            <td className="py-0.5 pr-2 text-right">{`${formatQty(workOrder.plannedQty)}개`}</td>
            <td className="py-0.5 pr-2">{formatDateTime(workOrder.plannedStartAt)}</td>
            <td className="py-0.5 pr-2">{formatDateTime(workOrder.plannedEndAt)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

function ProblemList({ label, lines }: { label: string; lines: Confirmation['skipped'] }) {
  return (
    <div>
      <h3 className="font-medium text-red-800">{label}</h3>
      <ul aria-label={label}>
        {lines.map((line) => (
          <li key={lineKey(line)}>{`${line.orderNo} 줄 ${line.lineNo}: ${line.message}`}</li>
        ))}
      </ul>
    </div>
  )
}

function lineKey(line: { orderNo: string; lineNo: number }): string {
  return `${line.orderNo}#${line.lineNo}`
}
