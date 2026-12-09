import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { getGameClock, startGameClock, stopGameClock } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import type { RegisteredSalesOrder } from '../api/types'
import { ErrorMessage } from '../components/ErrorMessage'
import { RegisteredMessage } from './RegisteredMessage'
import { SalesOrderForm } from './SalesOrderForm'

/**
 * 수주 입력 창. 여는 동안 시계를 멈춰 주문 시각이 연 시각에 머물고, 넣거나 닫으면 다시 켠다(CNF-08).
 * 열 때 이미 멈춰 있었으면 사람이 멈춘 것이므로 닫아도 켜지 않는다.
 */
export function SalesOrderDialog() {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [lastResult, setLastResult] = useState<RegisteredSalesOrder | null>(null)
  const [clockError, setClockError] = useState<unknown>(null)
  // 이 창이 멈췄는지. 멈추는 요청이 끝나기 전에 닫아도 그 결과를 기다려 켜도록 약속을 쥔다
  const pausing = useRef<Promise<boolean> | null>(null)

  // 창을 연 채 화면을 떠나면 닫기를 거치지 않는다. 이 창이 멈춘 시계는 여기서 켜야 공장이 선 채로 남지 않는다
  useEffect(
    () => () => {
      const left = pausing.current
      pausing.current = null
      // 창이 사라져 실패를 보일 곳이 없다. 위 막대의 공장 켜기로 다시 켤 수 있다
      if (left) void left.then((pausedHere) => (pausedHere ? startGameClock() : undefined)).catch(() => undefined)
    },
    [],
  )

  function openDialog() {
    setOpen(true)
    setClockError(null)
    setLastResult(null)
    pausing.current = pauseIfRunning()
  }

  async function pauseIfRunning(): Promise<boolean> {
    try {
      const clock = await queryClient.fetchQuery({ queryKey: queryKeys.gameClock, queryFn: getGameClock, staleTime: 0 })
      if (clock.paused) return false
      queryClient.setQueryData(queryKeys.gameClock, await stopGameClock())
      return true
    } catch (error) {
      setClockError(error)
      return false
    }
  }

  async function closeDialog() {
    setOpen(false)
    const pausedHere = await pausing.current
    pausing.current = null
    if (!pausedHere) return
    try {
      queryClient.setQueryData(queryKeys.gameClock, await startGameClock())
    } catch (error) {
      setClockError(error)
    }
  }

  function registered(result: RegisteredSalesOrder) {
    setLastResult(result)
    void closeDialog()
  }

  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-center gap-3">
        <button type="button" className="w-fit rounded bg-slate-900 px-4 py-1.5 text-sm text-white" onClick={openDialog}>
          수주 넣기 창 열기
        </button>
        {lastResult && <RegisteredMessage result={lastResult} />}
      </div>
      {!open && <ErrorMessage error={clockError} />}

      {open && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-slate-950/50 p-4">
          <section
            role="dialog"
            aria-modal="true"
            aria-label="수주 넣기"
            className="flex w-full max-w-4xl flex-col gap-3 rounded bg-white p-4 shadow-xl"
          >
            <p className="text-sm text-slate-600">창을 연 동안 공장 시계를 멈춥니다. 넣거나 닫으면 다시 켭니다.</p>
            <ErrorMessage error={clockError} />
            <SalesOrderForm onRegistered={registered} />
            <div className="flex justify-end">
              <button type="button" className="rounded border px-4 py-1.5 text-sm" onClick={() => void closeDialog()}>
                닫기
              </button>
            </div>
          </section>
        </div>
      )}
    </div>
  )
}
