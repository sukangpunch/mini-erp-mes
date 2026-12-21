import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { getResetStatus, resetFactory } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import { ErrorMessage } from '../components/ErrorMessage'

/**
 * 시험 서버를 처음 상태(게임 12-01 04:00, 거래 데이터 없음)로 되돌리는 버튼(RST-01, RST-07).
 * 초기화를 끈 환경이면 보이지 않는다. 누르면 무엇이 지워지는지 적은 창을 한 번 띄운다.
 */
export function ResetButton() {
  const queryClient = useQueryClient()
  const [asking, setAsking] = useState(false)
  // 켜고 끄는 것은 서버를 띄울 때 정해지므로 한 번만 묻는다
  const status = useQuery({ queryKey: queryKeys.resetStatus, queryFn: getResetStatus, staleTime: Infinity })
  const reset = useMutation({
    mutationFn: resetFactory,
    onSuccess: async (clock) => {
      setAsking(false)
      // 보던 수주, 작업지시, 카드가 모두 지난 공장의 것이므로 전부 다시 불러온다
      await queryClient.cancelQueries()
      queryClient.setQueryData(queryKeys.gameClock, clock)
      queryClient.setQueryData(queryKeys.confirmation, null)
      await queryClient.invalidateQueries({ predicate: (query) => query.queryKey[0] !== queryKeys.resetStatus[0] })
    },
  })

  if (!status.data?.enabled) return null

  return (
    <>
      <button
        type="button"
        className="rounded border border-slate-500 px-3 py-1 text-slate-100 disabled:opacity-50"
        disabled={reset.isPending}
        onClick={() => {
          reset.reset()
          setAsking(true)
        }}
      >
        처음으로
      </button>
      {asking && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 p-4">
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="reset-title"
            className="flex w-full max-w-md flex-col gap-3 rounded bg-white p-5 text-slate-900 shadow-xl"
          >
            <h2 id="reset-title" className="text-lg font-semibold">
              처음 상태로 되돌릴까요?
            </h2>
            <p className="text-sm">
              수주, 생산오더, 작업지시, 사이클, 실적, 재고, 출하, 시계와 에이전트의 호출 기록을 모두 지웁니다. 품목, 설비, 금형, 근무
              달력 같은 기준정보는 남습니다.
            </p>
            <p className="text-sm">시계는 게임 12-01 04:00 에 멈춘 채로 다시 시작합니다. 되돌릴 수 없습니다.</p>
            <ErrorMessage error={reset.error} />
            <div className="flex justify-end gap-2">
              <button type="button" className="rounded border px-3 py-1" onClick={() => setAsking(false)}>
                취소
              </button>
              <button
                type="button"
                className="rounded bg-red-700 px-3 py-1 text-white disabled:opacity-50"
                disabled={reset.isPending}
                onClick={() => reset.mutate()}
              >
                되돌리기
              </button>
            </div>
          </section>
        </div>
      )}
    </>
  )
}
