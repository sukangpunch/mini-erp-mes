import type { EquipmentStatus, LineType } from '../api/types'

/** 그림 한 칸의 픽셀 수. 캔버스에는 SCALE 배로 키워 그린다 */
export const SPRITE_SIZE = 16
export const SCALE = 3

// 색은 시나리오의 표를 따른다(docs/domain/scenarios/factory-screen.md). 가동 초록, 대기 노랑, 셋업 파랑, 고장 빨강, 비가동 회색
export const STATUS_COLOR: Record<EquipmentStatus, string> = {
  RUNNING: '#16a34a',
  IDLE: '#eab308',
  SETUP: '#2563eb',
  DOWN: '#dc2626',
  OFF: '#9ca3af',
}

export const STATUS_LABEL: Record<EquipmentStatus, string> = {
  RUNNING: '가동',
  IDLE: '대기',
  SETUP: '셋업',
  DOWN: '고장',
  OFF: '비가동',
}

export const UNKNOWN_LABEL = '모름'

const FRAME = '#334155'
const DETAIL = '#64748b'

// B: 몸통(상태 색), L: 등(상태 색. 고장이면 깜빡임), D: 쇠붙이, F: 테두리와 다리, .: 비움
const INJECTION = [
  '................',
  '..FFFF..........',
  '..FDDF..........',
  '...FF...........',
  '...FF...........',
  'FFFFFFFFFFFFFFF.',
  'FLLBBBBBBFDDFBF.',
  'FLLBBBBBBFDDFBF.',
  'FBBBBBBBBFDDFBF.',
  'FBBBBBBBBFDDFBF.',
  'FBBBBBBBBFDDFBF.',
  'FFFFFFFFFFFFFFF.',
  '.F...........F..',
  '.F...........F..',
  '................',
  '................',
]

const ASSEMBLY = [
  '................',
  '.......FFF......',
  '.......FDF......',
  '...FFFFFDF......',
  '...FDDDDDF......',
  '...FDF..........',
  '...FDF..........',
  'FFFFFFFFFFFFFFFF',
  'FLLBBBBBBBBBBBBF',
  'FLLBBBBBBBBBBBBF',
  'FBBBBBBBBBBBBBBF',
  'FFFFFFFFFFFFFFFF',
  '.F............F.',
  '.F............F.',
  '................',
  '................',
]

const SPRITES: Record<LineType, string[]> = { INJECTION, ASSEMBLY }

// 몸통이 시작하는 줄. 그 위가 찍을 때 움직이는 부분이다(사출기는 금형, 조립기는 누르개)
const BODY_ROW: Record<LineType, number> = { INJECTION: 5, ASSEMBLY: 7 }

// 위쪽 부분을 한 칸 내린 그림. 맨 아래 줄은 몸통에 가려지므로 버린다
const PRESSED: Record<LineType, string[]> = {
  INJECTION: lowerTop(INJECTION, BODY_ROW.INJECTION),
  ASSEMBLY: lowerTop(ASSEMBLY, BODY_ROW.ASSEMBLY),
}

function lowerTop(sprite: string[], bodyRow: number): string[] {
  return ['.'.repeat(SPRITE_SIZE), ...sprite.slice(0, bodyRow - 1), ...sprite.slice(bodyRow)]
}

/**
 * 설비 하나를 그린다. 그림은 라인의 종류로 고르고, 상태를 모르면 빈 테두리만 그린다.
 * lampOn 이 거짓이면 고장의 등을 끈다(깜빡임). pressed 면 위쪽 부분을 내려 찍는 순간을 그린다(SCR-06-3).
 */
export function drawEquipment(
  context: CanvasRenderingContext2D,
  type: LineType,
  status: EquipmentStatus | null,
  lampOn: boolean,
  pressed = false,
) {
  const size = SPRITE_SIZE * SCALE
  context.clearRect(0, 0, size, size)

  if (status === null) {
    context.strokeStyle = DETAIL
    context.setLineDash([SCALE * 2, SCALE])
    context.strokeRect(SCALE / 2, SCALE / 2, size - SCALE, size - SCALE)
    return
  }

  const body = STATUS_COLOR[status]
  const lamp = status === 'DOWN' && !lampOn ? FRAME : body
  const colors: Record<string, string> = { B: body, L: lamp, D: DETAIL, F: FRAME }
  const sprite = pressed ? PRESSED[type] : SPRITES[type]
  sprite.forEach((row, y) => {
    ;[...row].forEach((cell, x) => {
      const color = colors[cell]
      if (color === undefined) return
      context.fillStyle = color
      context.fillRect(x * SCALE, y * SCALE, SCALE, SCALE)
    })
  })
}
