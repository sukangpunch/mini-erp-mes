/** "2026-11-26T06:00:00" 를 "2026-11-26 06:00" 으로. core 의 시각은 시간대 표시가 없는 한국 시간이라 Date 로 바꾸지 않는다 */
export function formatDateTime(value: string): string {
  return value.slice(0, 16).replace('T', ' ')
}

/** 날짜("2026-11-26")에 날수를 더한다. 시간대에 흔들리지 않게 UTC 로 센다 */
export function addDays(date: string, days: number): string {
  const time = new Date(`${date}T00:00:00Z`)
  time.setUTCDate(time.getUTCDate() + days)
  return time.toISOString().slice(0, 10)
}
