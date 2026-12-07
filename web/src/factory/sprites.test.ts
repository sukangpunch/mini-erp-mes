import { describe, expect, it } from 'vitest'
import { SCALE, SPRITE_SIZE, STATUS_COLOR, drawEquipment } from './sprites'

// jsdom 은 캔버스를 그리지 못하므로 그리기 호출만 적어 두는 대역으로 본다
function recordingContext() {
  const fills: string[] = []
  const cells: { x: number; y: number; color: string }[] = []
  const strokes: number[][] = []
  const clears: number[][] = []
  let dash: number[] = []
  const context = {
    fillStyle: '',
    strokeStyle: '',
    fillRect(x: number, y: number) {
      fills.push(context.fillStyle)
      cells.push({ x, y, color: context.fillStyle })
    },
    strokeRect(...rect: number[]) {
      strokes.push(rect)
    },
    clearRect(...rect: number[]) {
      clears.push(rect)
    },
    setLineDash(segments: number[]) {
      dash = segments
    },
  }
  return {
    context: context as unknown as CanvasRenderingContext2D,
    fills,
    cells,
    strokes,
    clears,
    dash: () => dash,
  }
}

const count = (colors: string[], color: string) => colors.filter((c) => c === color).length

describe('drawEquipment', () => {
  it('다시 그리면 먼저 그림 칸 전체를 지운다', () => {
    // given
    const canvas = recordingContext()
    const size = SPRITE_SIZE * SCALE

    // when
    drawEquipment(canvas.context, 'INJECTION', 'RUNNING', true)

    // then
    expect(canvas.clears).toEqual([[0, 0, size, size]])
  })

  it.each(['RUNNING', 'IDLE', 'SETUP', 'OFF'] as const)('%s 이면 몸통을 그 상태의 색으로만 칠한다', (status) => {
    // given
    const canvas = recordingContext()

    // when
    drawEquipment(canvas.context, 'ASSEMBLY', status, true)

    // then
    expect(count(canvas.fills, STATUS_COLOR[status])).toBeGreaterThan(0)
    const others = Object.entries(STATUS_COLOR).filter(([key]) => key !== status)
    others.forEach(([, color]) => expect(count(canvas.fills, color)).toBe(0))
  })

  it('고장인데 등이 꺼진 순간이면 등만 테두리 색으로 칠하고 몸통은 빨강으로 둔다', () => {
    // given
    const on = recordingContext()
    const off = recordingContext()

    // when
    drawEquipment(on.context, 'INJECTION', 'DOWN', true)
    drawEquipment(off.context, 'INJECTION', 'DOWN', false)

    // then: 사출기 그림의 등(L)은 네 칸이다
    expect(count(on.fills, STATUS_COLOR.DOWN) - count(off.fills, STATUS_COLOR.DOWN)).toBe(4)
    expect(count(off.fills, STATUS_COLOR.DOWN)).toBeGreaterThan(0)
    expect(off.fills).toHaveLength(on.fills.length)
  })

  it('고장이 아니면 등이 꺼질 순간에도 같게 그린다', () => {
    // given
    const on = recordingContext()
    const off = recordingContext()

    // when
    drawEquipment(on.context, 'INJECTION', 'RUNNING', true)
    drawEquipment(off.context, 'INJECTION', 'RUNNING', false)

    // then
    expect(off.fills).toEqual(on.fills)
  })

  // 사출기는 5번째 줄부터, 조립기는 7번째 줄부터가 몸통이다
  it.each([
    ['INJECTION', 5],
    ['ASSEMBLY', 7],
  ] as const)('%s 가 찍는 순간이면 위쪽 부품만 한 칸 내려 그리고 몸통은 같게 그린다', (type, bodyRow) => {
    // given: SCR-06-3
    const rest = recordingContext()
    const pressed = recordingContext()
    const bodyTop = bodyRow * SCALE

    // when
    drawEquipment(rest.context, type, 'RUNNING', true, false)
    drawEquipment(pressed.context, type, 'RUNNING', true, true)

    // then
    const body = (cells: typeof rest.cells) => cells.filter((cell) => cell.y >= bodyTop)
    const topOf = (cells: typeof rest.cells) => Math.min(...cells.filter((cell) => cell.y < bodyTop).map((cell) => cell.y))
    expect(body(pressed.cells)).toEqual(body(rest.cells))
    expect(topOf(pressed.cells)).toBe(topOf(rest.cells) + SCALE)
  })

  it('상태를 모르면 칠하지 않고 점선 테두리만 그린다', () => {
    // given
    const canvas = recordingContext()

    // when
    drawEquipment(canvas.context, 'INJECTION', null, true)

    // then
    expect(canvas.fills).toHaveLength(0)
    expect(canvas.strokes).toHaveLength(1)
    expect(canvas.dash().length).toBeGreaterThan(0)
  })
})
