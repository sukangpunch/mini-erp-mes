import { describe, expect, it } from 'vitest'
import { addDays, formatDateTime, formatQty } from './format'

describe('formatDateTime', () => {
  it('초를 떼고 T 를 빈칸으로 바꾼다', () => {
    expect(formatDateTime('2026-11-26T06:00:00')).toBe('2026-11-26 06:00')
  })

  it('밀리초가 붙어 와도 분까지만 보인다', () => {
    expect(formatDateTime('2026-11-26T18:30:15.123')).toBe('2026-11-26 18:30')
  })
})

describe('formatQty', () => {
  it('천 단위마다 쉼표를 찍고 천보다 작으면 그대로 둔다', () => {
    expect(formatQty(1500)).toBe('1,500')
    expect(formatQty(1234567)).toBe('1,234,567')
    expect(formatQty(312)).toBe('312')
    expect(formatQty(0)).toBe('0')
  })
})

describe('addDays', () => {
  it('달과 해를 넘겨 센다', () => {
    expect(addDays('2026-11-28', 7)).toBe('2026-12-05')
    expect(addDays('2026-12-30', 7)).toBe('2027-01-06')
  })
})
