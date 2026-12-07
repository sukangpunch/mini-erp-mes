import type { EquipmentSnapshot, EquipmentState, LineSnapshot } from '../api/types'

/** connecting: 처음 붙는 중. open: 지금 상태를 받았다. lost: 끊겨 다시 붙는 중(SCR-03) */
export type Connection = 'connecting' | 'open' | 'lost'

export type FactoryState = {
  lines: LineSnapshot[]
  connection: Connection
}

export type FactoryAction =
  | { type: 'snapshot'; snapshot: EquipmentSnapshot }
  | { type: 'status'; status: EquipmentState }
  | { type: 'lost' }

export const initialFactoryState: FactoryState = { lines: [], connection: 'connecting' }

export function reduceFactory(state: FactoryState, action: FactoryAction): FactoryState {
  switch (action.type) {
    // 지금 상태는 통째로 바꾼다. 다시 붙을 때도 같아 끊긴 동안 놓친 것이 맞춰진다(SCR-01)
    case 'snapshot':
      return { lines: action.snapshot.lines, connection: 'open' }
    case 'status':
      return replaceEquipment(state, action.status)
    // 설비는 지우지 않고 흐리게 그린다(SCR-03)
    case 'lost':
      return { ...state, connection: 'lost' }
  }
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
