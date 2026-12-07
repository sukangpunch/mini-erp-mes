import { useEffect, useRef, useState } from 'react'
import type { EquipmentState, LineType, WorkProgress } from '../api/types'
import { formatDateTime, formatQty } from '../components/format'
import { SCALE, SPRITE_SIZE, STATUS_LABEL, UNKNOWN_LABEL, drawEquipment } from './sprites'
import { useFactoryStream } from './useFactoryStream'
import { usePress } from './usePress'

/** 고장의 등이 켜지고 꺼지는 간격 */
const BLINK_MS = 500

/** 공장의 설비를 라인별로 상태의 색으로 그리고 그 아래에 진척을 보인다. core 의 SSE 로 받은 것만 그린다 */
export function FactoryScreen() {
  const { lines, progress, strokes, connection } = useFactoryStream()
  const lampOn = useBlink()

  return (
    <section className="flex flex-col gap-3 rounded border bg-white p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="font-semibold">공장</h2>
        {connection === 'lost' && (
          <p role="status" className="rounded bg-amber-100 px-2 py-1 text-sm text-amber-900">
            연결 끊김, 다시 붙는 중
          </p>
        )}
      </div>
      {connection === 'connecting' && <p className="text-sm text-slate-500">공장에 붙는 중</p>}
      {/* 끊긴 동안은 마지막 색을 믿지 않게 흐리게 그린다(SCR-03) */}
      <div className={`flex flex-col gap-4 ${connection === 'lost' ? 'opacity-40' : ''}`}>
        {lines.map((line) => (
          <div key={line.name} className="flex flex-col gap-1 sm:flex-row sm:items-start sm:gap-4">
            <h3 className="w-24 shrink-0 pt-4 text-sm text-slate-600">{line.name}</h3>
            <ul className="flex flex-wrap gap-3">
              {line.equipment.map((equipment) => (
                <EquipmentTile
                  key={equipment.code}
                  type={line.type}
                  equipment={equipment}
                  lampOn={lampOn}
                  work={progress[equipment.code]}
                  strokes={strokes[equipment.code] ?? 0}
                />
              ))}
            </ul>
          </div>
        ))}
      </div>
    </section>
  )
}

function useBlink(): boolean {
  const [on, setOn] = useState(true)
  useEffect(() => {
    const timer = setInterval(() => setOn((value) => !value), BLINK_MS)
    return () => clearInterval(timer)
  }, [])
  return on
}

type EquipmentTileProps = {
  type: LineType
  equipment: EquipmentState
  lampOn: boolean
  /** undefined 면 진척을 아직 받지 않았다 */
  work: WorkProgress | null | undefined
  strokes: number
}

// 글자는 그림 밖에 둔다(루트의 설계 규칙). 그림의 라벨은 화면 읽기와 시험이 쓴다
function EquipmentTile({ type, equipment, lampOn, work, strokes }: EquipmentTileProps) {
  const canvas = useRef<HTMLCanvasElement>(null)
  const pressed = usePress(strokes)
  const size = SPRITE_SIZE * SCALE
  const label = equipment.status === null ? UNKNOWN_LABEL : STATUS_LABEL[equipment.status]

  useEffect(() => {
    const context = canvas.current?.getContext('2d')
    if (!context) return
    drawEquipment(context, type, equipment.status, lampOn, pressed)
  }, [type, equipment.status, lampOn, pressed])

  return (
    <li className="flex w-20 flex-col items-center gap-0.5" title={describe(equipment, label)}>
      <canvas
        ref={canvas}
        role="img"
        aria-label={`${equipment.code} ${label}`}
        width={size}
        height={size}
        style={{ imageRendering: 'pixelated' }}
      />
      <span className="font-mono text-xs">{equipment.code}</span>
      <span className="text-xs text-slate-500">{label}</span>
      <WorkProgressView code={equipment.code} work={work} />
    </li>
  )
}

// 만든 수량/지시 수량과 막대(SCR-06). 보일 작업지시가 없으면 "작업 없음"이다(SCR-07)
function WorkProgressView({ code, work }: { code: string; work: WorkProgress | null | undefined }) {
  if (work === undefined) return null
  if (work === null) return <span className="text-xs text-slate-400">작업 없음</span>

  // 지시보다 더 만들 수 있으므로 막대는 가득 찬 데서 멈춘다
  const percent = work.plannedQty > 0 ? Math.min(100, (work.producedQty / work.plannedQty) * 100) : 0
  const quantities = `${formatQty(work.producedQty)}/${formatQty(work.plannedQty)}`
  return (
    <>
      <span className="font-mono text-xs">{work.itemCode}</span>
      <span className="font-mono text-xs">{quantities}</span>
      {/* 읽어 주는 값도 최댓값에서 멈추고, 넘게 만든 숫자는 글로 준다 */}
      <div
        role="progressbar"
        aria-label={`${code} 진척`}
        aria-valuemin={0}
        aria-valuemax={work.plannedQty}
        aria-valuenow={Math.min(work.producedQty, work.plannedQty)}
        aria-valuetext={quantities}
        className="h-1.5 w-full overflow-hidden rounded bg-slate-200"
      >
        <div className="h-full bg-emerald-600" style={{ width: `${percent}%` }} />
      </div>
    </>
  )
}

function describe(equipment: EquipmentState, label: string): string {
  const parts = [label]
  if (equipment.since) parts.push(`${formatDateTime(equipment.since)}부터`)
  if (equipment.reason) parts.push(equipment.reason)
  return parts.join(', ')
}
