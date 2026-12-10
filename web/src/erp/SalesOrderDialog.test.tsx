import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { mockFetch, type RecordedCall } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { SalesOrderDialog } from './SalesOrderDialog'

const running = { gameTime: '2026-12-10T09:00:00', paused: false, speed: 60 }
const paused = { ...running, paused: true }

const master = {
  'GET /api/master/customers': { body: [{ customerId: 4, customerName: 'D사' }] },
  'GET /api/master/items?type=FINISHED': { body: [{ itemCode: 'F-LH', itemName: '도어 몰딩 LH', itemType: 'FINISHED' }] },
}

const clockCalls = (calls: RecordedCall[]) =>
  calls.filter((call) => call.method === 'POST' && call.path.startsWith('/api/game-clock')).map((call) => call.path)

describe('SalesOrderDialog', () => {
  it('창을 열면 흐르던 시계를 멈추고, 넣으면 창을 닫고 다시 켠다 (CNF-08-1)', async () => {
    // given
    let clock = running
    const calls = mockFetch({
      ...master,
      'GET /api/game-clock': () => ({ body: clock }),
      'POST /api/game-clock/stop': () => {
        clock = paused
        return { body: paused }
      },
      'POST /api/game-clock/start': () => {
        clock = running
        return { body: running }
      },
      'POST /api/erp/sales-orders': {
        status: 201,
        body: { orderNo: 'SO-20261210-0001', customerId: 4, customerName: 'D사', customerPoNo: null, orderedAt: '2026-12-10T09:00:00', lines: [] },
      },
    })
    renderWithProviders(<SalesOrderDialog />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '수주 넣기 창 열기' }))
    const dialog = await screen.findByRole('dialog', { name: '수주 넣기' })
    await screen.findByRole('option', { name: 'D사' })
    await waitFor(() => expect(clockCalls(calls)).toEqual(['/api/game-clock/stop']))
    await userEvent.type(screen.getByLabelText('수량'), '200')
    await userEvent.click(screen.getByRole('button', { name: '수주 넣기' }))

    // then: 주문 시각은 core 가 멈춘 시계로 채운다
    await waitFor(() => expect(dialog).not.toBeInTheDocument())
    expect(await screen.findByText('SO-20261210-0001 을 넣었습니다')).toBeInTheDocument()
    await waitFor(() => expect(clockCalls(calls)).toEqual(['/api/game-clock/stop', '/api/game-clock/start']))
  })

  it('넣지 않고 닫아도 시계를 다시 켠다 (CNF-08-2)', async () => {
    // given
    const calls = mockFetch({
      ...master,
      'GET /api/game-clock': { body: running },
      'POST /api/game-clock/stop': { body: paused },
      'POST /api/game-clock/start': { body: running },
    })
    renderWithProviders(<SalesOrderDialog />)
    await userEvent.click(await screen.findByRole('button', { name: '수주 넣기 창 열기' }))
    await waitFor(() => expect(clockCalls(calls)).toEqual(['/api/game-clock/stop']))

    // when
    await userEvent.click(screen.getByRole('button', { name: '닫기' }))

    // then
    await waitFor(() => expect(clockCalls(calls)).toEqual(['/api/game-clock/stop', '/api/game-clock/start']))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(calls.some((call) => call.path === '/api/erp/sales-orders')).toBe(false)
  })

  it('창을 연 채 다른 쪽으로 옮겨 창이 사라져도 시계를 다시 켠다', async () => {
    // given
    const calls = mockFetch({
      ...master,
      'GET /api/game-clock': { body: running },
      'POST /api/game-clock/stop': { body: paused },
      'POST /api/game-clock/start': { body: running },
    })
    const { unmount } = renderWithProviders(<SalesOrderDialog />)
    await userEvent.click(await screen.findByRole('button', { name: '수주 넣기 창 열기' }))
    await waitFor(() => expect(clockCalls(calls)).toEqual(['/api/game-clock/stop']))

    // when: 닫기를 누르지 않고 화면을 떠난다
    unmount()

    // then: 창이 멈춘 시계를 아무도 켜지 않으면 공장이 선 채로 남는다
    await waitFor(() => expect(clockCalls(calls)).toEqual(['/api/game-clock/stop', '/api/game-clock/start']))
  })

  it('열 때 이미 멈춰 있었으면 멈추지도 켜지도 않는다 (CNF-08-3)', async () => {
    // given: 사람이 공장을 멈춰 두었다
    const calls = mockFetch({ ...master, 'GET /api/game-clock': { body: paused } })
    renderWithProviders(<SalesOrderDialog />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '수주 넣기 창 열기' }))
    await screen.findByRole('option', { name: 'D사' })
    await userEvent.click(screen.getByRole('button', { name: '닫기' }))

    // then
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(clockCalls(calls)).toEqual([])
  })

  it('따라잡는 중이라 멈추지 못하면 그 이유를 보이고 닫을 때 켜지 않는다', async () => {
    // given
    const calls = mockFetch({
      ...master,
      'GET /api/game-clock': { body: running },
      'POST /api/game-clock/stop': {
        status: 422,
        body: { code: 'GAME_CLOCK_CATCHING_UP', message: '따라잡는 동안에는 공장을 멈출 수 없습니다', details: [] },
      },
    })
    renderWithProviders(<SalesOrderDialog />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '수주 넣기 창 열기' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('따라잡는 동안에는 공장을 멈출 수 없습니다')
    await userEvent.click(screen.getByRole('button', { name: '닫기' }))

    // then
    expect(clockCalls(calls)).toEqual(['/api/game-clock/stop'])
  })
})
