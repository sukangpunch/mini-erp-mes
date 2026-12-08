import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { WorkOrderList } from './WorkOrderList'

const workOrder = {
  workOrderNo: 'WO-20261126-7',
  equipmentCode: 'eq03',
  moldCode: 'M-01',
  itemCode: 'S-LH',
  workDate: '2026-11-26',
  plannedQty: 104,
  plannedStartAt: '2026-11-26T06:00:00',
  plannedEndAt: '2026-11-26T12:00:00',
  status: 'RUNNING',
}

describe('WorkOrderList', () => {
  it('작업지시를 설비, 금형, 품목, 상태와 함께 그린다', async () => {
    // given
    mockFetch({ 'GET /api/mes/work-orders?page=0&size=20': { body: { items: [workOrder], page: 0, size: 20, total: 1 } } })

    // when
    renderWithProviders(<WorkOrderList />)

    // then
    expect(await screen.findByText('WO-20261126-7')).toBeInTheDocument()
    expect(screen.getByText('eq03')).toBeInTheDocument()
    expect(screen.getByText('M-01')).toBeInTheDocument()
    expect(screen.getByText('진행 중')).toBeInTheDocument()
    expect(screen.getByText('2026-11-26 12:00')).toBeInTheDocument()
  })

  it('첫 응답이 오기 전에는 불러오는 중이라고 보인다', async () => {
    // given
    mockFetch({ 'GET /api/mes/work-orders?page=0&size=20': { body: { items: [workOrder], page: 0, size: 20, total: 1 } } })

    // when
    renderWithProviders(<WorkOrderList />)

    // then
    expect(screen.getByText('불러오는 중')).toBeInTheDocument()
    expect(await screen.findByText('WO-20261126-7')).toBeInTheDocument()
    expect(screen.queryByText('불러오는 중')).not.toBeInTheDocument()
  })

  it('다음 쪽을 누르면 다음 쪽을 읽고 쪽 번호도 그 쪽으로 바뀐다', async () => {
    // given
    const calls = mockFetch({
      'GET /api/mes/work-orders?page=0&size=20': { body: { items: [workOrder], page: 0, size: 20, total: 21 } },
      'GET /api/mes/work-orders?page=1&size=20': {
        body: { items: [{ ...workOrder, workOrderNo: 'WO-20261125-3' }], page: 1, size: 20, total: 21 },
      },
    })
    renderWithProviders(<WorkOrderList />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '다음' }))

    // then
    expect(await screen.findByText('WO-20261125-3')).toBeInTheDocument()
    expect(screen.getByText('2 / 2 쪽 (전체 21)')).toBeInTheDocument()
    expect(calls.map((call) => call.path)).toContain('/api/mes/work-orders?page=1&size=20')
  })
})
