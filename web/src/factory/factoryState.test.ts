import { describe, expect, it } from 'vitest'
import type { EquipmentSnapshot, WorkProgress } from '../api/types'
import { type FactoryState, initialFactoryState, reduceFactory } from './factoryState'

const WO_A: WorkProgress = { workOrderNo: 'WO-20261124-000001', itemCode: 'S-SM1-LH', producedQty: 312, plannedQty: 500, cycleCount: 312 }
const WO_B: WorkProgress = { workOrderNo: 'WO-20261124-000002', itemCode: 'S-SM1-LH', producedQty: 0, plannedQty: 800, cycleCount: 0 }

const snapshot: EquipmentSnapshot = {
  lines: [
    {
      name: '사출 1라인',
      type: 'INJECTION',
      equipment: [
        { code: 'eq01', status: 'RUNNING', since: '2026-11-24T07:00:00', reason: null },
        { code: 'eq02', status: 'IDLE', since: '2026-11-24T06:00:00', reason: null },
      ],
    },
  ],
  progress: [
    { code: 'eq01', work: WO_A },
    { code: 'eq02', work: null },
  ],
}

function opened(): FactoryState {
  return reduceFactory(initialFactoryState, { type: 'snapshot', snapshot })
}

describe('reduceFactory', () => {
  it('지금 상태를 받으면 설비와 진척을 통째로 바꾸고 붙은 것으로 본다', () => {
    // given
    const lost: FactoryState = { ...initialFactoryState, connection: 'lost' }

    // when
    const next = reduceFactory(lost, { type: 'snapshot', snapshot })

    // then: SCR-06-4
    expect(next).toEqual({ lines: snapshot.lines, progress: { eq01: WO_A, eq02: null }, strokes: {}, connection: 'open' })
  })

  it('바뀐 상태는 코드가 같은 설비 하나만 바꾼다', () => {
    // given
    const open = opened()

    // when
    const next = reduceFactory(open, {
      type: 'status',
      status: { code: 'eq01', status: 'DOWN', since: '2026-11-24T14:20:00', reason: '히터 단선' },
    })

    // then
    expect(next.lines[0].equipment).toEqual([
      { code: 'eq01', status: 'DOWN', since: '2026-11-24T14:20:00', reason: '히터 단선' },
      snapshot.lines[0].equipment[1],
    ])
  })

  it('모르는 설비의 상태는 받지 않고 그대로 둔다', () => {
    // given
    const open = opened()

    // when
    const next = reduceFactory(open, {
      type: 'status',
      status: { code: 'eq21', status: 'RUNNING', since: '2026-11-24T14:20:00', reason: null },
    })

    // then
    expect(next).toBe(open)
  })

  it('1분 요약을 받으면 설비마다의 진척을 바꾼다', () => {
    // given: SCR-06-1, SCR-07-1. eq01 은 WO-A 를 다 만들고 WO-B 의 셋업 중이다
    const open = opened()

    // when
    const next = reduceFactory(open, { type: 'progress', summary: { equipment: [{ code: 'eq01', work: WO_B }, { code: 'eq02', work: null }] } })

    // then
    expect(next.progress).toEqual({ eq01: WO_B, eq02: null })
  })

  it('같은 작업지시에서 사이클 수가 늘면 그 설비의 금형만 한 번 움직인다', () => {
    // given: SCR-06-3. eq02 는 작업지시가 없어 그대로다
    const open = opened()
    const next313 = { ...WO_A, producedQty: 313, cycleCount: 313 }

    // when
    const next = reduceFactory(open, { type: 'progress', summary: { equipment: [{ code: 'eq01', work: next313 }, { code: 'eq02', work: null }] } })

    // then
    expect(next.strokes).toEqual({ eq01: 1 })
    expect(next.progress.eq01).toEqual(next313)
  })

  it('사이클 수가 그대로면 움직이지 않는다', () => {
    // given
    const open = opened()

    // when
    const next = reduceFactory(open, { type: 'progress', summary: { equipment: [{ code: 'eq01', work: WO_A }] } })

    // then
    expect(next.strokes).toEqual({})
  })

  it('작업지시가 바뀌면 사이클 수가 늘어도 움직이지 않는다', () => {
    // given: 앞 작업지시의 사이클 수와 새 작업지시의 사이클 수는 견줄 수 없다
    const open = opened()

    // when
    const next = reduceFactory(open, {
      type: 'progress',
      summary: { equipment: [{ code: 'eq01', work: { ...WO_B, producedQty: 400, cycleCount: 400 } }] },
    })

    // then
    expect(next.strokes).toEqual({})
  })

  it('다시 붙어 지금 상태를 받으면 진척은 바꾸되 금형은 움직이지 않는다', () => {
    // given: 한 번 움직인 뒤에 끊겼다
    const moved = reduceFactory(opened(), { type: 'progress', summary: { equipment: [{ code: 'eq01', work: { ...WO_A, cycleCount: 313 } }] } })
    const lost = reduceFactory(moved, { type: 'lost' })

    // when
    const next = reduceFactory(lost, {
      type: 'snapshot',
      snapshot: { ...snapshot, progress: [{ code: 'eq01', work: { ...WO_A, producedQty: 320, cycleCount: 320 } }] },
    })

    // then
    expect(next.progress.eq01?.cycleCount).toBe(320)
    expect(next.strokes).toEqual({ eq01: 1 })
  })

  it('끊기면 설비와 진척은 그대로 두고 끊긴 것으로 본다', () => {
    // given
    const open = opened()

    // when
    const next = reduceFactory(open, { type: 'lost' })

    // then
    expect(next).toEqual({ ...open, connection: 'lost' })
  })
})
