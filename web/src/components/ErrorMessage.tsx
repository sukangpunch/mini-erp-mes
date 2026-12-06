import { ApiError } from '../api/client'

/** core 의 오류는 message 와 details 를 그대로, 그 밖의 오류(연결 실패 등)는 한 줄로 보인다 */
export function ErrorMessage({ error }: { error: unknown }) {
  if (error == null) return null
  const message = error instanceof ApiError ? error.body.message : 'core 에 연결하지 못했습니다'
  const details = error instanceof ApiError ? error.body.details : []
  return (
    <div role="alert" className="rounded border border-red-300 bg-red-50 px-3 py-2 text-sm text-red-800">
      <p>{message}</p>
      {details.length > 0 && (
        <ul className="mt-1 list-disc pl-5">
          {details.map((detail, index) => (
            // 같은 문장이 두 번 올 수 있어 순서를 key 에 넣는다
            <li key={`${index}-${detail}`}>{detail}</li>
          ))}
        </ul>
      )}
    </div>
  )
}
