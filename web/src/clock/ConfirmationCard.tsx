import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { confirmJob, getConfirmation } from '../api/endpoints'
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

  const card = confirmation.data
  if (!card) return null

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
              <ul aria-label="이어서 가는 작업지시" className="font-mono text-xs">
                {otherWorkOrders.map((workOrder) => (
                  <li key={workOrder.workOrderNo}>
                    {`${workOrder.orderNo} 줄 ${workOrder.lineNo} ${describeWorkOrder(workOrder)}`}
                  </li>
                ))}
              </ul>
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

function PlannedLineItem({ line, workOrders }: { line: PlannedLine; workOrders: ConfirmationWorkOrder[] }) {
  const name = `${line.orderNo} 줄 ${line.lineNo}`
  const lateness = line.lateDays > 0 ? ` (${line.lateDays}일 늦음)` : ' (납기 맞춤)'
  return (
    <li aria-label={name} className="rounded border p-2">
      <p>
        {`${name} ${line.itemCode} ${formatQty(line.orderQty)}개: 예약 ${formatQty(line.reservedQty)}, 생산 ${formatQty(line.makeQty)}`}
      </p>
      <p className={line.lateDays > 0 ? 'text-amber-800' : 'text-slate-600'}>{`${line.readyDate} 준비${lateness}`}</p>
      {workOrders.length > 0 && (
        <ul className="mt-1 font-mono text-xs">
          {workOrders.map((workOrder) => (
            <li key={workOrder.workOrderNo}>{describeWorkOrder(workOrder)}</li>
          ))}
        </ul>
      )}
    </li>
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

function describeWorkOrder(workOrder: ConfirmationWorkOrder): string {
  return `${workOrder.equipmentCode} ${workOrder.moldCode} ${workOrder.itemCode} ${formatQty(workOrder.plannedQty)}개 ${formatDateTime(workOrder.plannedStartAt)} ~ ${formatDateTime(workOrder.plannedEndAt)}`
}

function lineKey(line: { orderNo: string; lineNo: number }): string {
  return `${line.orderNo}#${line.lineNo}`
}
