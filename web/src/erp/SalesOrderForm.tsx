import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { getCustomers, getGameClock, getItems, registerSalesOrder } from '../api/endpoints'
import { queryKeys } from '../api/queryKeys'
import type { RegisteredSalesOrder } from '../api/types'
import { ErrorMessage } from '../components/ErrorMessage'
import { addDays } from '../components/format'
import { RegisteredMessage } from './RegisteredMessage'

/** 납기를 미리 채울 때 게임 날짜에 더하는 날수. 사람이 고칠 수 있다 */
const DEFAULT_LEAD_DAYS = 7

const fieldClass = 'rounded border px-2 py-1'

/**
 * 수주 한 건(줄 하나)을 넣는다. 고객과 완제품은 목록에서 고르고, 주문한 시각은 보내지 않아 core 가 게임 시계로 채운다.
 * 고르지 않은 칸은 목록의 첫 값을 쓴다.
 */
export function SalesOrderForm({ onRegistered }: { onRegistered?: (result: RegisteredSalesOrder) => void } = {}) {
  const queryClient = useQueryClient()
  const clock = useQuery({ queryKey: queryKeys.gameClock, queryFn: getGameClock })
  const customers = useQuery({ queryKey: queryKeys.customers, queryFn: getCustomers })
  const items = useQuery({ queryKey: queryKeys.items('FINISHED'), queryFn: () => getItems('FINISHED') })

  const [customerId, setCustomerId] = useState<number | null>(null)
  const [itemCode, setItemCode] = useState<string | null>(null)
  const [orderQty, setOrderQty] = useState('')
  const [customerPoNo, setCustomerPoNo] = useState('')
  // 사람이 고치기 전에는 비워 두고 게임 날짜에서 계산한 값을 보인다
  const [dueDate, setDueDate] = useState<string | null>(null)

  const defaultDueDate = clock.data ? addDays(clock.data.gameTime.slice(0, 10), DEFAULT_LEAD_DAYS) : ''
  const chosenCustomerId = customerId ?? customers.data?.[0]?.customerId ?? null
  const chosenItemCode = itemCode ?? items.data?.[0]?.itemCode ?? null
  const chosenDueDate = dueDate ?? defaultDueDate

  const register = useMutation({
    mutationFn: registerSalesOrder,
    onSuccess: (result) => {
      setOrderQty('')
      setCustomerPoNo('')
      onRegistered?.(result)
      return queryClient.invalidateQueries({ queryKey: queryKeys.allSalesOrders })
    },
  })

  const ready = chosenCustomerId !== null && chosenItemCode !== null && chosenDueDate !== ''

  function submit(event: FormEvent) {
    event.preventDefault()
    if (!ready) return
    register.mutate({
      customerId: chosenCustomerId,
      customerPoNo: customerPoNo.trim() === '' ? null : customerPoNo.trim(),
      lines: [{ itemCode: chosenItemCode, orderQty: Number(orderQty), dueDate: chosenDueDate }],
    })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded border bg-white p-4">
      <h2 className="font-semibold">수주 넣기</h2>
      {/* 보내는 동안 칸을 잠근다. 응답이 오면 수량과 발주번호를 비우므로, 그 사이에 고친 값이 지워지지 않게 한다 */}
      <fieldset disabled={register.isPending} className="grid grid-cols-1 gap-3 sm:grid-cols-5">
        <label className="flex flex-col gap-1 text-sm">
          고객
          <select
            className={fieldClass}
            value={chosenCustomerId ?? ''}
            onChange={(event) => setCustomerId(Number(event.target.value))}
          >
            {customers.data?.map((customer) => (
              <option key={customer.customerId} value={customer.customerId}>
                {customer.customerName}
              </option>
            ))}
          </select>
        </label>
        <label className="flex flex-col gap-1 text-sm">
          품목
          <select className={fieldClass} value={chosenItemCode ?? ''} onChange={(event) => setItemCode(event.target.value)}>
            {items.data?.map((item) => (
              <option key={item.itemCode} value={item.itemCode}>
                {item.itemCode} {item.itemName}
              </option>
            ))}
          </select>
        </label>
        <label className="flex flex-col gap-1 text-sm">
          수량
          <input
            className={fieldClass}
            type="number"
            min={1}
            required
            value={orderQty}
            onChange={(event) => setOrderQty(event.target.value)}
          />
        </label>
        <label className="flex flex-col gap-1 text-sm">
          납기
          <input
            className={fieldClass}
            type="date"
            required
            value={chosenDueDate}
            onChange={(event) => setDueDate(event.target.value)}
          />
        </label>
        <label className="flex flex-col gap-1 text-sm">
          고객 발주번호
          <input
            className={fieldClass}
            maxLength={50}
            placeholder="없어도 됨"
            value={customerPoNo}
            onChange={(event) => setCustomerPoNo(event.target.value)}
          />
        </label>
      </fieldset>
      <div className="flex items-center gap-3">
        <button
          type="submit"
          className="rounded bg-slate-900 px-4 py-1.5 text-sm text-white disabled:opacity-50"
          disabled={!ready || register.isPending}
        >
          수주 넣기
        </button>
        {register.isSuccess && <RegisteredMessage result={register.data} />}
      </div>
      <ErrorMessage error={register.error ?? customers.error ?? items.error} />
    </form>
  )
}
