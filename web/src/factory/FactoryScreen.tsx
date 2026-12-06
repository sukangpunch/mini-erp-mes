import { useEffect, useRef, useState } from 'react'
import type { EquipmentState, LineType } from '../api/types'
import { formatDateTime } from '../components/format'
import { SCALE, SPRITE_SIZE, STATUS_LABEL, UNKNOWN_LABEL, drawEquipment } from './sprites'
import { useFactoryStream } from './useFactoryStream'

/** 고장의 등이 켜지고 꺼지는 간격 */
const BLINK_MS = 500

/** 공장의 설비를 라인별로 상태의 색으로 그린다. core 의 SSE 로 받은 것만 그린다 */
export function FactoryScreen() {
  const { lines, connection } = useFactoryStream()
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
                <EquipmentTile key={equipment.code} type={line.type} equipment={equipment} lampOn={lampOn} />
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
}

// 글자는 그림 밖에 둔다(루트의 설계 규칙). 그림의 라벨은 화면 읽기와 시험이 쓴다
function EquipmentTile({ type, equipment, lampOn }: EquipmentTileProps) {
  const canvas = useRef<HTMLCanvasElement>(null)
  const size = SPRITE_SIZE * SCALE
  const label = equipment.status === null ? UNKNOWN_LABEL : STATUS_LABEL[equipment.status]

  useEffect(() => {
    const context = canvas.current?.getContext('2d')
    if (!context) return
    drawEquipment(context, type, equipment.status, lampOn)
  }, [type, equipment.status, lampOn])

  return (
    <li className="flex w-14 flex-col items-center gap-0.5" title={describe(equipment, label)}>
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
    </li>
  )
}

function describe(equipment: EquipmentState, label: string): string {
  const parts = [label]
  if (equipment.since) parts.push(`${formatDateTime(equipment.since)}부터`)
  if (equipment.reason) parts.push(equipment.reason)
  return parts.join(', ')
}
