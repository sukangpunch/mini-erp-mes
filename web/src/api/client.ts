import type { ErrorBody } from './types'

/** core 가 2xx 가 아닌 응답을 준 것. 본문은 core 의 오류 모양이다 */
export class ApiError extends Error {
  readonly status: number
  readonly body: ErrorBody

  constructor(status: number, body: ErrorBody) {
    super(body.message)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

function isErrorBody(value: unknown): value is ErrorBody {
  if (typeof value !== 'object' || value === null) return false
  const body = value as Record<string, unknown>
  return typeof body.code === 'string' && typeof body.message === 'string' && Array.isArray(body.details)
}

async function request<T>(path: string, init?: RequestInit): Promise<{ status: number; body: T }> {
  const response = await fetch(path, {
    ...init,
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
  })
  if (!response.ok) {
    // core 가 꺼져 개발 서버의 프록시가 답한 것처럼 오류 본문이 core 의 모양이 아닐 수 있다
    const body: unknown = await response.json().catch(() => null)
    throw new ApiError(
      response.status,
      isErrorBody(body) ? body : { code: 'UNKNOWN', message: `요청이 실패했습니다 (${response.status})`, details: [] },
    )
  }
  // 204 는 본문이 없다. 읽으면 실패하므로 null 로 돌려준다
  if (response.status === NO_CONTENT) return { status: response.status, body: null as T }
  return { status: response.status, body: (await response.json()) as T }
}

const NO_CONTENT = 204

export async function getJson<T>(path: string): Promise<T> {
  return (await request<T>(path)).body
}

/** 찾는 것이 없으면 core 가 204 로 답하는 API. 그때 null 이다 */
export async function getJsonOrNull<T>(path: string): Promise<T | null> {
  return (await request<T | null>(path)).body
}

/** 상태 코드로 결과가 갈리는 API(새로 저장한 201, 이미 있던 것의 200)를 위해 상태 코드도 함께 돌려준다 */
export function postJsonWithStatus<T>(path: string, body?: unknown): Promise<{ status: number; body: T }> {
  return request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) })
}

export async function postJson<T>(path: string, body?: unknown): Promise<T> {
  return (await postJsonWithStatus<T>(path, body)).body
}
