import { describe, expect, it } from 'vitest'
import type { EquipmentSnapshot } from '../api/types'
import { initialFactoryState, reduceFactory } from './factoryState'

const snapshot: EquipmentSnapshot = {
  lines: [
    {
      name: '사출 1라인',
      type: 'INJECTION',
      equipment: [{ code: 'eq05', status: 'DOWN', since: '2026-11-24T14:00:00', reason: '히터 단선' }],
    },
  ],
}

describe('reduceFactory', () => {
  it('지금 상태를 받으면 통째로 바꾸고 붙은 것으로 본다', () => {
    // given
    const lost = { lines: [], connection: 'lost' as const }

    // when
    const next = reduceFactory(lost, { type: 'snapshot', snapshot })

    // then
    expect(next).toEqual({ lines: snapshot.lines, connection: 'open' })
  })

  it('바뀐 상태는 코드가 같은 설비 하나만 바꾼다', () => {
    // given
    const open = reduceFactory(initialFactoryState, { type: 'snapshot', snapshot })

    // when
    const next = reduceFactory(open, {
      type: 'status',
      status: { code: 'eq05', status: 'RUNNING', since: '2026-11-24T14:20:00', reason: null },
    })

    // then
    expect(next.lines[0].equipment).toEqual([{ code: 'eq05', status: 'RUNNING', since: '2026-11-24T14:20:00', reason: null }])
  })

  it('모르는 설비의 상태는 받지 않고 그대로 둔다', () => {
    // given
    const open = reduceFactory(initialFactoryState, { type: 'snapshot', snapshot })

    // when
    const next = reduceFactory(open, {
      type: 'status',
      status: { code: 'eq21', status: 'RUNNING', since: '2026-11-24T14:20:00', reason: null },
    })

    // then
    expect(next).toBe(open)
  })

  it('끊기면 설비는 그대로 두고 끊긴 것으로 본다', () => {
    // given
    const open = reduceFactory(initialFactoryState, { type: 'snapshot', snapshot })

    // when
    const next = reduceFactory(open, { type: 'lost' })

    // then
    expect(next).toEqual({ lines: snapshot.lines, connection: 'lost' })
  })
})
