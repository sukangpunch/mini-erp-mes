import { act, renderHook } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { PRESS_MS, usePress } from './usePress'

describe('usePress', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('처음 그릴 때는 이미 움직인 횟수가 있어도 누르지 않는다', () => {
    // given: 다시 붙은 화면이 앞서 움직인 횟수를 그대로 받는다

    // when
    const { result } = renderHook(({ strokes }) => usePress(strokes), { initialProps: { strokes: 3 } })

    // then
    expect(result.current).toBe(false)
  })

  it('움직인 횟수가 오르면 잠깐 눌렸다가 돌아온다', () => {
    // given: SCR-06-3
    vi.useFakeTimers()
    const { result, rerender } = renderHook(({ strokes }) => usePress(strokes), { initialProps: { strokes: 0 } })

    // when
    rerender({ strokes: 1 })

    // then
    expect(result.current).toBe(true)

    // when
    act(() => vi.advanceTimersByTime(PRESS_MS))

    // then
    expect(result.current).toBe(false)
  })
})
