import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { ShipmentList } from './ShipmentList'

describe('ShipmentList', () => {
  it('첫 쪽의 출하를 수주 줄과 품목 이름을 붙여 그린다', async () => {
    // given: INV-04-1
    const calls = mockFetch({
      'GET /api/erp/shipments?page=0&size=20': {
        body: {
          items: [
            {
              shipmentNo: 'SH-20261203-000002',
              orderNo: 'SO-20261201-000001',
              lineNo: 1,
              itemCode: 'F-BM1-LH',
              itemName: '벨트라인 몰딩 LH',
              qty: 100,
              shippedAt: '2026-12-03T06:00:00',
            },
          ],
          page: 0,
          size: 20,
          total: 1,
        },
      },
    })

    // when
    renderWithProviders(<ShipmentList />)

    // then
    expect(await screen.findByText('SH-20261203-000002')).toBeInTheDocument()
    expect(screen.getByText('SO-20261201-000001 / 1')).toBeInTheDocument()
    expect(screen.getByText('벨트라인 몰딩 LH')).toBeInTheDocument()
    expect(screen.getByText('2026-12-03 06:00')).toBeInTheDocument()
    expect(screen.getByText('1 / 1 쪽 (전체 1)')).toBeInTheDocument()
    expect(calls[0].path).toBe('/api/erp/shipments?page=0&size=20')
  })

  it('보낸 것이 없으면 아직 없다고 보인다', async () => {
    // given: INV-04-2
    mockFetch({ 'GET /api/erp/shipments?page=0&size=20': { body: { items: [], page: 0, size: 20, total: 0 } } })

    // when
    renderWithProviders(<ShipmentList />)

    // then
    expect(await screen.findByText('아직 보낸 것이 없습니다')).toBeInTheDocument()
  })
})
