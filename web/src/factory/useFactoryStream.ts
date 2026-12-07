import { useEffect, useReducer } from 'react'
import type { EquipmentSnapshot, EquipmentState, ProgressSummary } from '../api/types'
import { type FactoryState, initialFactoryState, reduceFactory } from './factoryState'

export const STREAM_URL = '/api/stream'
/** core 는 15초마다 빈 신호를 보낸다. 두 번 거르면 끊긴 것으로 본다(SCR-03-2) */
export const SILENCE_LIMIT_MS = 30_000

/** core 의 SSE 에 붙어 공장의 지금 상태를 들고 있는다. 화면이 내려가면 연결을 닫는다 */
export function useFactoryStream(): FactoryState {
  const [state, dispatch] = useReducer(reduceFactory, initialFactoryState)

  useEffect(() => {
    let source: EventSource
    let watchdog: ReturnType<typeof setTimeout> | undefined

    // 무엇이든 받으면 시계를 다시 건다
    const resetWatchdog = () => {
      clearTimeout(watchdog)
      watchdog = setTimeout(reconnect, SILENCE_LIMIT_MS)
    }

    const connect = () => {
      source = new EventSource(STREAM_URL)
      listen(source, 'equipment.snapshot', (data) => {
        resetWatchdog()
        dispatch({ type: 'snapshot', snapshot: JSON.parse(data) as EquipmentSnapshot })
      })
      listen(source, 'equipment.status', (data) => {
        resetWatchdog()
        dispatch({ type: 'status', status: JSON.parse(data) as EquipmentState })
      })
      listen(source, 'equipment.progress', (data) => {
        resetWatchdog()
        dispatch({ type: 'progress', summary: JSON.parse(data) as ProgressSummary })
      })
      listen(source, 'heartbeat', resetWatchdog)
      // 브라우저가 스스로 다시 붙는다. 다시 붙으면 지금 상태가 먼저 온다.
      // core 가 밀린 화면의 응답을 끝낼 때도 여기로 온다(SCR-08)
      source.onerror = () => dispatch({ type: 'lost' })
      resetWatchdog()
    }

    // 소리 없이 끊긴 연결은 브라우저가 알아채지 못하므로 닫고 새로 붙는다
    const reconnect = () => {
      dispatch({ type: 'lost' })
      source.close()
      connect()
    }

    connect()
    return () => {
      clearTimeout(watchdog)
      source.close()
    }
  }, [])

  return state
}

function listen(source: EventSource, name: string, handle: (data: string) => void) {
  source.addEventListener(name, (event) => handle((event as MessageEvent<string>).data))
}
