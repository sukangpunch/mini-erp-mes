import type { RegisteredSalesOrder } from '../api/types'

/** 넣은 수주의 번호. 같은 발주번호의 같은 수주가 다시 왔으면 이미 있던 번호를 알린다 */
export function RegisteredMessage({ result }: { result: RegisteredSalesOrder }) {
  return (
    <span className="text-sm text-emerald-700">
      {result.created
        ? `${result.order.orderNo} 을 넣었습니다`
        : `같은 발주번호의 같은 수주가 이미 있습니다 (${result.order.orderNo})`}
    </span>
  )
}
