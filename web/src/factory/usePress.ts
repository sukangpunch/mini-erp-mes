import { useEffect, useRef, useState } from 'react'

/** 금형이 내려가 있는 시간. 배속 60 에서 1분 요약은 1초마다 오므로 그보다 짧게 둔다 */
export const PRESS_MS = 300

/** 움직인 횟수가 오를 때마다 잠깐 참이 된다(SCR-06-3). 처음 그릴 때의 횟수로는 움직이지 않는다 */
export function usePress(strokes: number): boolean {
  const [pressed, setPressed] = useState(false)
  const seen = useRef(strokes)

  useEffect(() => {
    if (strokes === seen.current) return
    seen.current = strokes
    setPressed(true)
    const timer = setTimeout(() => setPressed(false), PRESS_MS)
    return () => clearTimeout(timer)
  }, [strokes])

  return pressed
}
