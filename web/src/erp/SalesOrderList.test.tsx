import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { SalesOrderList } from './SalesOrderList'

describe('SalesOrderList', () => {
  it('첫 쪽의 수주를 줄마다 그린다', async () => {
    // given
    const calls = mockFetch({
      'GET /api/erp/sales-orders?page=0&size=20': {
        body: {
          items: [
            { orderNo: 'SO-20261128-0002', customerId: 1, customerName: 'A사', customerPoNo: null, orderedAt: '2026-11-28T09:30:00', lineCount: 1 },
            { orderNo: 'SO-20261128-0001', customerId: 2, customerName: 'B사', customerPoNo: 'PO-7', orderedAt: '2026-11-28T08:00:00', lineCount: 2 },
          ],
          page: 0,
          size: 20,
          total: 2,
        },
      },
    })

    // when
    renderWithProviders(<SalesOrderList />)

    // then
    expect(await screen.findByText('SO-20261128-0002')).toBeInTheDocument()
    expect(screen.getByText('PO-7')).toBeInTheDocument()
    expect(screen.getByText('2026-11-28 08:00')).toBeInTheDocument()
    expect(screen.getByText('1 / 1 쪽 (전체 2)')).toBeInTheDocument()
    expect(calls[0].path).toBe('/api/erp/sales-orders?page=0&size=20')
  })

  it('수주가 없으면 없다고 보인다', async () => {
    // given
    mockFetch({ 'GET /api/erp/sales-orders?page=0&size=20': { body: { items: [], page: 0, size: 20, total: 0 } } })

    // when
    renderWithProviders(<SalesOrderList />)

    // then
    expect(await screen.findByText('수주가 없습니다')).toBeInTheDocument()
  })
})
