import type { EquipmentProgress, EquipmentSnapshot, EquipmentState, LineSnapshot, ProgressSummary, WorkProgress } from '../api/types'

/** connecting: 처음 붙는 중. open: 지금 상태를 받았다. lost: 끊겨 다시 붙는 중(SCR-03) */
export type Connection = 'connecting' | 'open' | 'lost'

export type FactoryState = {
  lines: LineSnapshot[]
  /** 설비 코드마다의 진척. null 이면 보일 작업지시가 없다(SCR-07) */
  progress: Record<string, WorkProgress | null>
  /** 설비 코드마다 금형이 움직인 횟수. 같은 작업지시에서 사이클 수가 늘 때마다 1 오른다(SCR-06-3) */
  strokes: Record<string, number>
  connection: Connection
}

export type FactoryAction =
  | { type: 'snapshot'; snapshot: EquipmentSnapshot }
  | { type: 'status'; status: EquipmentState }
  | { type: 'progress'; summary: ProgressSummary }
  | { type: 'lost' }

export const initialFactoryState: FactoryState = { lines: [], progress: {}, strokes: {}, connection: 'connecting' }

export function reduceFactory(state: FactoryState, action: FactoryAction): FactoryState {
  switch (action.type) {
    // 지금 상태는 통째로 바꾼다. 다시 붙을 때도 같아 끊긴 동안 놓친 것이 맞춰진다(SCR-01). 금형은 움직이지 않는다
    case 'snapshot':
      return { ...state, lines: action.snapshot.lines, progress: toRecord(action.snapshot.progress), connection: 'open' }
    case 'status':
      return replaceEquipment(state, action.status)
    case 'progress':
      return applyProgress(state, action.summary.equipment)
    // 설비는 지우지 않고 흐리게 그린다(SCR-03)
    case 'lost':
      return { ...state, connection: 'lost' }
  }
}

function toRecord(progress: EquipmentProgress[]): Record<string, WorkProgress | null> {
  return Object.fromEntries(progress.map(({ code, work }) => [code, work]))
}

// 지금 상태에 없는 설비는 받지 않는다. 설비를 더하면 배포 뒤 다시 붙을 때 생긴다(SCR-04-2)
function replaceEquipment(state: FactoryState, status: EquipmentState): FactoryState {
  const known = state.lines.some((line) => line.equipment.some((equipment) => equipment.code === status.code))
  if (!known) return state

  return {
    ...state,
    lines: state.lines.map((line) => ({
      ...line,
      equipment: line.equipment.map((equipment) => (equipment.code === status.code ? status : equipment)),
    })),
  }
}

// 작업지시가 바뀌면 앞의 사이클 수와 견줄 수 없으므로 움직이지 않는다
function applyProgress(state: FactoryState, equipment: EquipmentProgress[]): FactoryState {
  const strokes = { ...state.strokes }
  equipment.forEach(({ code, work }) => {
    const before = state.progress[code]
    if (before && work && before.workOrderNo === work.workOrderNo && work.cycleCount > before.cycleCount) {
      strokes[code] = (strokes[code] ?? 0) + 1
    }
  })
  return { ...state, progress: { ...state.progress, ...toRecord(equipment) }, strokes }
}
