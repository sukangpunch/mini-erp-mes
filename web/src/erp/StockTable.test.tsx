import { screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { StockTable } from './StockTable'

describe('StockTable', () => {
  it('품목마다 현재고, 예약, 쓸 수 있는 수를 그린다', async () => {
    // given: INV-02-2. 성형품 103개 가운데 100개가 수주 줄 몫으로 잡혔다
    mockFetch({
      'GET /api/erp/stock': {
        body: [
          { itemCode: 'F-BM1-LH', itemName: '벨트라인 몰딩 LH', itemType: 'FINISHED', onHandQty: 0, reservedQty: 0, availableQty: 0 },
          { itemCode: 'S-BM1-LH', itemName: '벨트라인 몰딩 LH 성형품', itemType: 'SEMI', onHandQty: 103, reservedQty: 100, availableQty: 3 },
        ],
      },
    })

    // when
    renderWithProviders(<StockTable />)

    // then
    const semi = within(await screen.findByRole('row', { name: /S-BM1-LH/ }))
    expect(semi.getByText('벨트라인 몰딩 LH 성형품')).toBeInTheDocument()
    expect(semi.getByText('성형품')).toBeInTheDocument()
    expect(semi.getByText('103')).toBeInTheDocument()
    expect(semi.getByText('100')).toBeInTheDocument()
    expect(semi.getByText('3')).toBeInTheDocument()
    expect(within(screen.getByRole('row', { name: /F-BM1-LH/ })).getByText('완제품')).toBeInTheDocument()
  })

  it('core 가 실패하면 그 이유를 보인다', async () => {
    // given: 답을 정하지 않은 요청은 500 이다
    mockFetch({})

    // when
    renderWithProviders(<StockTable />)

    // then
    expect(await screen.findByRole('alert')).toBeInTheDocument()
  })
})
