import { vi } from 'vitest'

/** 브라우저의 EventSource 를 대신한다. 시험이 core 가 보낸 것처럼 이벤트를 넣고, 끊김을 일으킨다 */
export class FakeEventSource {
  static instances: FakeEventSource[] = []

  readonly url: string
  closed = false
  onerror: ((event: Event) => void) | null = null
  private readonly listeners = new Map<string, ((event: MessageEvent<string>) => void)[]>()

  constructor(url: string) {
    this.url = url
    FakeEventSource.instances.push(this)
  }

  addEventListener(name: string, listener: (event: MessageEvent<string>) => void) {
    this.listeners.set(name, [...(this.listeners.get(name) ?? []), listener])
  }

  close() {
    this.closed = true
  }

  /** core 가 이름 있는 이벤트 하나를 보낸 것처럼 */
  emit(name: string, data: unknown) {
    const event = new MessageEvent(name, { data: JSON.stringify(data) })
    this.listeners.get(name)?.forEach((listener) => listener(event))
  }

  /** 연결이 끊긴 것처럼 */
  fail() {
    this.onerror?.(new Event('error'))
  }
}

/** 전역 EventSource 를 가짜로 바꾸고, 만들어진 연결들을 돌려준다(마지막이 지금의 연결) */
export function mockEventSource(): FakeEventSource[] {
  FakeEventSource.instances = []
  vi.stubGlobal('EventSource', FakeEventSource)
  return FakeEventSource.instances
}
