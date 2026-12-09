import { Outlet } from 'react-router'
import { ConfirmationCard } from './clock/ConfirmationCard'
import { TopBar } from './clock/TopBar'

/** 모든 쪽의 위에 시뮬레이션 막대를 두고 아래에 쪽을 그린다. 확인을 기다리는 카드는 어느 쪽에서든 뜬다 */
export function Layout() {
  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <TopBar />
      <ConfirmationCard />
      <main className="mx-auto max-w-6xl px-4 py-6">
        <Outlet />
      </main>
    </div>
  )
}
