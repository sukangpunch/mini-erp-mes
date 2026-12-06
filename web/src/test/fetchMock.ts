import { vi } from 'vitest'

type Reply = { status?: number; body: unknown }
/** "GET /api/game-clock" 처럼 방법과 경로(물음표 뒤 포함)를 열쇠로 답을 정한다. 함수면 요청 본문을 받아 답을 만든다 */
type Routes = Record<string, Reply | ((body: unknown) => Reply)>

export type RecordedCall = { method: string; path: string; body: unknown }

/** 전역 fetch 를 가짜로 바꾼다. 정하지 않은 요청은 시험을 실패시키려고 500 을 준다 */
export function mockFetch(routes: Routes): RecordedCall[] {
  const calls: RecordedCall[] = []
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: string, init?: RequestInit) => {
      const method = init?.method ?? 'GET'
      const body: unknown = typeof init?.body === 'string' ? JSON.parse(init.body) : undefined
      calls.push({ method, path: input, body })
      const route = routes[`${method} ${input}`]
      const reply = typeof route === 'function' ? route(body) : route
      if (reply === undefined) {
        return new Response(JSON.stringify({ code: 'NOT_MOCKED', message: `${method} ${input}`, details: [] }), { status: 500 })
      }
      return new Response(JSON.stringify(reply.body), { status: reply.status ?? 200 })
    }),
  )
  return calls
}
