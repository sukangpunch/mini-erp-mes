import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { NavLink } from 'react-router'
import { getGameClock, startGameClock, stopGameClock } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import { ErrorMessage } from '../components/ErrorMessage'
import { formatDateTime } from '../components/format'
import { ResetButton } from './ResetButton'

/** 배속 288 이면 실제 2초에 게임 약 10분이 흐른다. 분 단위로 보이므로 2초마다 읽으면 충분하다 */
const CLOCK_REFRESH_MS = 2_000

export function TopBar() {
  const queryClient = useQueryClient()
  const clock = useQuery({ queryKey: queryKeys.gameClock, queryFn: getGameClock, refetchInterval: CLOCK_REFRESH_MS })
  const toggle = useMutation({
    mutationFn: (paused: boolean) => (paused ? startGameClock() : stopGameClock()),
    onSuccess: async (next) => {
      // 누르기 전에 나간 조회가 늦게 와서 옛 상태로 덮지 않게 먼저 거둔다
      await queryClient.cancelQueries({ queryKey: queryKeys.gameClock })
      queryClient.setQueryData(queryKeys.gameClock, next)
    },
  })

  return (
    <header className="border-b bg-slate-900 text-slate-100">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-6 px-4 py-3">
        <span className="font-semibold">mini-erp-mes</span>
        <nav className="flex gap-3 text-sm">
          <NavLink to="/erp" className={({ isActive }) => (isActive ? 'underline' : 'opacity-70')}>
            ERP 수주
          </NavLink>
          <NavLink to="/mes" className={({ isActive }) => (isActive ? 'underline' : 'opacity-70')}>
            MES 작업지시
          </NavLink>
        </nav>
        <div className="ml-auto flex items-center gap-3 text-sm">
          {clock.data && (
            <>
              <span className="font-mono">{formatDateTime(clock.data.gameTime)}</span>
              <span className={clock.data.paused ? 'text-amber-300' : 'text-emerald-300'}>
                {clock.data.paused ? '멈춤' : '가동 중'}
              </span>
              <span className="opacity-60">x{clock.data.speed}</span>
              <button
                type="button"
                className="rounded bg-slate-100 px-3 py-1 text-slate-900 disabled:opacity-50"
                disabled={toggle.isPending}
                onClick={() => toggle.mutate(clock.data.paused)}
              >
                {clock.data.paused ? '공장 켜기' : '공장 멈추기'}
              </button>
              <ResetButton />
            </>
          )}
        </div>
      </div>
      {(clock.error ?? toggle.error) && (
        <div className="mx-auto max-w-6xl px-4 pb-3">
          <ErrorMessage error={toggle.error ?? clock.error} />
        </div>
      )}
    </header>
  )
}
