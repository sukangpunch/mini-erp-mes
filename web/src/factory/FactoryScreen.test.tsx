import { act, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { EquipmentSnapshot } from '../api/types'
import { type FakeEventSource, mockEventSource } from '../test/eventSourceMock'
import { renderWithProviders } from '../test/render'
import { FactoryScreen } from './FactoryScreen'

// core 의 EquipmentSnapshotResponse 와 같은 칸. 시나리오의 공장을 줄였다(docs/domain/scenarios/factory-screen.md)
const snapshot: EquipmentSnapshot = {
  lines: [
    {
      name: '사출 1라인',
      type: 'INJECTION',
      equipment: [
        { code: 'eq04', status: 'RUNNING', since: '2026-11-24T06:00:00', reason: null },
        { code: 'eq05', status: 'DOWN', since: '2026-11-24T14:00:00', reason: '히터 단선' },
      ],
    },
    {
      name: '조립 1라인',
      type: 'ASSEMBLY',
      equipment: [{ code: 'as01', status: null, since: null, reason: null }],
    },
  ],
  progress: [
    { code: 'as01', work: null },
    { code: 'eq04', work: { workOrderNo: 'WO-20261124-000001', itemCode: 'S-SM1-LH', producedQty: 312, plannedQty: 500, cycleCount: 312 } },
    { code: 'eq05', work: null },
  ],
}

describe('FactoryScreen', () => {
  let sources: FakeEventSource[]

  beforeEach(() => {
    sources = mockEventSource()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  function send(name: string, data: unknown) {
    act(() => sources.at(-1)?.emit(name, data))
  }

  it('붙자마자 받은 지금 상태대로 라인 순서와 설비 순서로 그리고 기록이 없는 설비는 모름이다', () => {
    // given: SCR-01-1, SCR-01-2, SCR-04-1
    renderWithProviders(<FactoryScreen />)

    // when
    send('equipment.snapshot', snapshot)

    // then
    expect(sources[0].url).toBe('/api/stream')
    expect(screen.getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent)).toEqual(['사출 1라인', '조립 1라인'])
    expect(screen.getAllByRole('img').map((image) => image.getAttribute('aria-label'))).toEqual([
      'eq04 가동',
      'eq05 고장',
      'as01 모름',
    ])
    expect(screen.getByTitle('고장, 2026-11-24 14:00부터, 히터 단선')).toBeInTheDocument()
  })

  it('붙자마자 받은 진척대로 설비 아래에 품목과 만든 수량/지시 수량과 막대를 보이고 보일 작업지시가 없으면 작업 없음이다', () => {
    // given: SCR-06-4, SCR-07-2
    renderWithProviders(<FactoryScreen />)

    // when
    send('equipment.snapshot', snapshot)

    // then
    expect(screen.getByText('S-SM1-LH')).toBeInTheDocument()
    expect(screen.getByText('312/500')).toBeInTheDocument()
    const bar = screen.getByRole('progressbar', { name: 'eq04 진척' })
    expect(bar).toHaveAttribute('aria-valuenow', '312')
    expect(bar).toHaveAttribute('aria-valuemax', '500')
    expect(screen.getAllByText('작업 없음')).toHaveLength(2)
    expect(screen.getAllByRole('progressbar')).toHaveLength(1)
  })

  it('1분 요약이 오면 그 숫자와 막대로 바꾸고 천 단위에 쉼표를 찍는다', () => {
    // given: SCR-06-1, SCR-06-2, SCR-07-1
    renderWithProviders(<FactoryScreen />)
    send('equipment.snapshot', snapshot)

    // when: eq04 는 다음 작업지시로 넘어갔고 eq05 는 작업지시를 받았다
    send('equipment.progress', {
      equipment: [
        { code: 'as01', work: null },
        { code: 'eq04', work: { workOrderNo: 'WO-20261124-000002', itemCode: 'S-SM1-RH', producedQty: 0, plannedQty: 800, cycleCount: 0 } },
        { code: 'eq05', work: { workOrderNo: 'WO-20261124-000003', itemCode: 'S-BM1-LH', producedQty: 200, plannedQty: 1500, cycleCount: 100 } },
      ],
    })

    // then
    expect(screen.getByText('0/800')).toBeInTheDocument()
    expect(screen.getByText('200/1,500')).toBeInTheDocument()
    expect(screen.getByRole('progressbar', { name: 'eq05 진척' })).toHaveAttribute('aria-valuenow', '200')
    expect(screen.getAllByText('작업 없음')).toHaveLength(1)
  })

  it('지시보다 더 만들면 숫자는 그대로 보이고 막대의 값은 지시 수량에서 멈춘다', () => {
    // given: 캐비티 2인 금형으로 511개를 지시하면 마지막 사이클에서 512개가 된다
    renderWithProviders(<FactoryScreen />)
    send('equipment.snapshot', snapshot)

    // when
    send('equipment.progress', {
      equipment: [
        { code: 'as01', work: null },
        { code: 'eq04', work: { workOrderNo: 'WO-20261124-000001', itemCode: 'S-SM1-LH', producedQty: 512, plannedQty: 511, cycleCount: 256 } },
        { code: 'eq05', work: null },
      ],
    })

    // then: 읽어 주는 값이 최댓값을 넘지 않고, 실제 숫자는 글로 따로 준다
    expect(screen.getByText('512/511')).toBeInTheDocument()
    const bar = screen.getByRole('progressbar', { name: 'eq04 진척' })
    expect(bar).toHaveAttribute('aria-valuenow', '511')
    expect(bar).toHaveAttribute('aria-valuetext', '512/511')
  })

  it('지금 상태가 바뀌면 그 설비만 다시 그린다', () => {
    // given: SCR-02-1
    renderWithProviders(<FactoryScreen />)
    send('equipment.snapshot', snapshot)

    // when
    send('equipment.status', { code: 'eq05', status: 'RUNNING', since: '2026-11-24T14:20:00', reason: null })

    // then
    expect(screen.getByRole('img', { name: 'eq05 가동' })).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'eq04 가동' })).toBeInTheDocument()
    expect(screen.getByRole('img', { name: 'as01 모름' })).toBeInTheDocument()
  })

  it('지금 상태에 없는 설비의 소식은 그리지 않는다', () => {
    // given
    renderWithProviders(<FactoryScreen />)
    send('equipment.snapshot', snapshot)

    // when
    send('equipment.status', { code: 'eq21', status: 'RUNNING', since: '2026-11-24T14:20:00', reason: null })

    // then
    expect(screen.getAllByRole('img')).toHaveLength(3)
    expect(screen.queryByRole('img', { name: /eq21/ })).not.toBeInTheDocument()
  })

  it('연결이 끊기면 그림 밖에 끊겼다고 알리고 다시 붙어 지금 상태를 받으면 알림을 거둔다', () => {
    // given: SCR-03-1
    renderWithProviders(<FactoryScreen />)
    send('equipment.snapshot', snapshot)

    // when
    act(() => sources[0].fail())

    // then: 끊긴 동안에도 설비는 그대로 놓여 있다
    expect(screen.getByRole('status')).toHaveTextContent('연결 끊김, 다시 붙는 중')
    expect(screen.getAllByRole('img')).toHaveLength(3)

    // when: 브라우저가 다시 붙어 지금 상태를 받는다
    send('equipment.snapshot', { lines: [{ ...snapshot.lines[0], equipment: [snapshot.lines[0].equipment[0]] }], progress: [] })

    // then
    expect(screen.queryByText('연결 끊김, 다시 붙는 중')).not.toBeInTheDocument()
    expect(screen.getAllByRole('img').map((image) => image.getAttribute('aria-label'))).toEqual(['eq04 가동'])
  })

  it('빈 신호가 오는 동안은 붙어 있고 30초 동안 아무것도 못 받으면 끊긴 것으로 보고 다시 붙는다', () => {
    // given: SCR-03-2
    vi.useFakeTimers()
    renderWithProviders(<FactoryScreen />)
    send('equipment.snapshot', snapshot)

    // when: 20초에 빈 신호가 오고 그 뒤로 29초가 지난다
    act(() => vi.advanceTimersByTime(20_000))
    send('heartbeat', {})
    act(() => vi.advanceTimersByTime(29_000))

    // then
    expect(screen.queryByText('연결 끊김, 다시 붙는 중')).not.toBeInTheDocument()

    // when: 1초가 더 지나 마지막 소식에서 30초가 된다
    act(() => vi.advanceTimersByTime(1_000))

    // then
    expect(screen.getByRole('status')).toHaveTextContent('연결 끊김, 다시 붙는 중')
    expect(sources[0].closed).toBe(true)
    expect(sources).toHaveLength(2)
  })

  it('화면이 내려가면 연결을 닫는다', () => {
    // given
    const { unmount } = renderWithProviders(<FactoryScreen />)

    // when
    unmount()

    // then
    expect(sources[0].closed).toBe(true)
  })
})
