type Props = {
  page: number
  size: number
  total: number
  /** 다른 쪽을 읽는 중이면 참. 두 버튼을 잠근다 */
  loading?: boolean
  onChange: (page: number) => void
}

/** 0 부터 센 쪽 번호를 받아 앞뒤로 옮긴다 */
export function Pager({ page, size, total, loading = false, onChange }: Props) {
  const lastPage = Math.max(0, Math.ceil(total / size) - 1)
  return (
    <div className="flex items-center gap-3 text-sm">
      <button
        type="button"
        className="rounded border px-2 py-1 disabled:opacity-40"
        disabled={loading || page <= 0}
        onClick={() => onChange(page - 1)}
      >
        이전
      </button>
      <span>
        {page + 1} / {lastPage + 1} 쪽 (전체 {total})
      </span>
      <button
        type="button"
        className="rounded border px-2 py-1 disabled:opacity-40"
        disabled={loading || page >= lastPage}
        onClick={() => onChange(page + 1)}
      >
        다음
      </button>
    </div>
  )
}
