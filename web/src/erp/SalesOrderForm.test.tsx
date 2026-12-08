import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { SalesOrderForm } from './SalesOrderForm'

const routes = {
  'GET /api/game-clock': { body: { gameTime: '2026-11-28T09:30:00', paused: false, speed: 288 } },
  'GET /api/master/customers': { body: [{ customerId: 1, customerName: 'A사' }, { customerId: 2, customerName: 'B사' }] },
  'GET /api/master/items?type=FINISHED': {
    body: [
      { itemCode: 'F-LH', itemName: '도어 몰딩 LH', itemType: 'FINISHED' },
      { itemCode: 'F-RH', itemName: '도어 몰딩 RH', itemType: 'FINISHED' },
    ],
  },
}

describe('SalesOrderForm', () => {
  it('납기를 게임 날짜에서 7일 뒤로 미리 채운다', async () => {
    // given
    mockFetch(routes)

    // when
    renderWithProviders(<SalesOrderForm />)

    // then
    await waitFor(() => expect(screen.getByLabelText('납기')).toHaveValue('2026-12-05'))
  })

  it('고른 고객과 품목, 수량, 납기로 수주를 보내고 받은 수주번호를 보인다', async () => {
    // given
    const calls = mockFetch({
      ...routes,
      'POST /api/erp/sales-orders': { status: 201, body: { orderNo: 'SO-20261128-0001', customerId: 2, customerName: 'B사', customerPoNo: 'PO-7', orderedAt: '2026-11-28T09:30:00', lines: [] } },
    })
    renderWithProviders(<SalesOrderForm />)
    await screen.findByRole('option', { name: 'B사' })
    await screen.findByRole('option', { name: 'F-RH 도어 몰딩 RH' })

    // when
    await userEvent.selectOptions(screen.getByLabelText('고객'), 'B사')
    await userEvent.selectOptions(screen.getByLabelText('품목'), 'F-RH 도어 몰딩 RH')
    await userEvent.type(screen.getByLabelText('수량'), '500')
    await userEvent.type(screen.getByLabelText('고객 발주번호'), 'PO-7')
    await userEvent.click(screen.getByRole('button', { name: '수주 넣기' }))

    // then
    expect(await screen.findByText('SO-20261128-0001 을 넣었습니다')).toBeInTheDocument()
    expect(calls.find((call) => call.method === 'POST')?.body).toEqual({
      customerId: 2,
      customerPoNo: 'PO-7',
      lines: [{ itemCode: 'F-RH', orderQty: 500, dueDate: '2026-12-05' }],
    })
  })

  it('발주번호를 비우면 null 로 보낸다', async () => {
    // given
    const calls = mockFetch({
      ...routes,
      'POST /api/erp/sales-orders': { status: 201, body: { orderNo: 'SO-20261128-0002', customerId: 1, customerName: 'A사', customerPoNo: null, orderedAt: '2026-11-28T09:30:00', lines: [] } },
    })
    renderWithProviders(<SalesOrderForm />)
    await screen.findByRole('option', { name: 'A사' })
    await screen.findByRole('option', { name: 'F-LH 도어 몰딩 LH' })

    // when
    await userEvent.type(screen.getByLabelText('수량'), '100')
    await userEvent.click(screen.getByRole('button', { name: '수주 넣기' }))

    // then
    await screen.findByText('SO-20261128-0002 을 넣었습니다')
    expect(calls.find((call) => call.method === 'POST')?.body).toMatchObject({ customerId: 1, customerPoNo: null })
  })

  it('같은 발주번호의 같은 수주를 다시 보내 200 을 받으면 이미 있다고 보인다', async () => {
    // given
    mockFetch({
      ...routes,
      'POST /api/erp/sales-orders': { status: 200, body: { orderNo: 'SO-20261128-0001', customerId: 1, customerName: 'A사', customerPoNo: 'PO-7', orderedAt: '2026-11-28T09:30:00', lines: [] } },
    })
    renderWithProviders(<SalesOrderForm />)
    await screen.findByRole('option', { name: 'A사' })
    await screen.findByRole('option', { name: 'F-LH 도어 몰딩 LH' })

    // when
    await userEvent.type(screen.getByLabelText('수량'), '500')
    await userEvent.type(screen.getByLabelText('고객 발주번호'), 'PO-7')
    await userEvent.click(screen.getByRole('button', { name: '수주 넣기' }))

    // then
    expect(await screen.findByText('같은 발주번호의 같은 수주가 이미 있습니다 (SO-20261128-0001)')).toBeInTheDocument()
  })

  it('core 가 거절하면 이유를 줄마다 보인다', async () => {
    // given
    mockFetch({
      ...routes,
      'POST /api/erp/sales-orders': {
        status: 400,
        body: { code: 'INVALID_REQUEST', message: '요청이 올바르지 않습니다', details: ['lines[0].orderQty: 수량은 0보다 커야 합니다'] },
      },
    })
    renderWithProviders(<SalesOrderForm />)
    await screen.findByRole('option', { name: 'A사' })
    await screen.findByRole('option', { name: 'F-LH 도어 몰딩 LH' })

    // when
    await userEvent.type(screen.getByLabelText('수량'), '1')
    await userEvent.click(screen.getByRole('button', { name: '수주 넣기' }))

    // then
    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('요청이 올바르지 않습니다')
    expect(alert).toHaveTextContent('lines[0].orderQty: 수량은 0보다 커야 합니다')
  })
})
