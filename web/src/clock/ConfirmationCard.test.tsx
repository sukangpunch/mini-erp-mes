import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import type { Confirmation } from '../api/types'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { ConfirmationCard } from './ConfirmationCard'

const empty: Confirmation = {
  jobType: 'PLAN',
  dueAt: '2026-12-10T05:00:00',
  message: '계획 1줄, 건너뜀 1줄',
  planned: [],
  skipped: [],
  shipped: [],
  short: [],
  failed: [],
  workOrders: [],
}

const plan: Confirmation = {
  ...empty,
  planned: [
    { orderNo: 'SO-1', lineNo: 1, itemCode: 'F-LH', orderQty: 300, reservedQty: 100, makeQty: 200, readyDate: '2026-12-13', lateDays: 1 },
  ],
  skipped: [{ orderNo: 'SO-2', lineNo: 1, code: 'PLANNING_NO_USABLE_MOLD', message: '쓸 수 있는 금형이 없습니다' }],
  workOrders: [
    {
      orderNo: 'SO-1',
      lineNo: 1,
      equipmentCode: 'eq03',
      workOrderNo: 'WO-1',
      moldCode: 'M-01',
      itemCode: 'S-LH',
      plannedQty: 312,
      plannedStartAt: '2026-12-11T06:00:00',
      plannedEndAt: '2026-12-11T14:20:00',
    },
    {
      orderNo: 'SO-9',
      lineNo: 2,
      equipmentCode: 'eq05',
      workOrderNo: 'WO-0',
      moldCode: 'M-02',
      itemCode: 'S-RH',
      plannedQty: 100,
      plannedStartAt: '2026-12-10T06:00:00',
      plannedEndAt: '2026-12-10T08:00:00',
    },
  ],
}

const running = { gameTime: '2026-12-10T05:00:00', paused: false, speed: 60 }

/** 카드가 품목 이름을 찾는 기준정보 */
const items = {
  'GET /api/master/items': {
    body: [
      { itemCode: 'F-LH', itemName: '몰딩 좌', itemType: 'FINISHED' },
      { itemCode: 'S-LH', itemName: '몰딩 좌 성형품', itemType: 'SEMI' },
    ],
  },
}

/** 표의 한 줄을 칸마다의 글자로 읽는다 */
function cellsOf(row: HTMLElement): string[] {
  return within(row).getAllByRole('cell').map((cell) => cell.textContent ?? '')
}

describe('ConfirmationCard', () => {
  it('기다리는 계획이 있으면 줄마다 예약과 생산 수량, 그 줄의 작업지시를 칸 이름이 있는 표로 보인다 (CNF-01-1)', async () => {
    // given
    mockFetch({ 'GET /api/game-clock/confirmation': { body: plan }, ...items })

    // when
    renderWithProviders(<ConfirmationCard />)

    // then
    const card = await screen.findByRole('dialog', { name: '12-10 05:00 계획 확인' })
    const line = within(card).getByRole('listitem', { name: 'SO-1 줄 1' })
    await waitFor(() => expect(line).toHaveTextContent('F-LH 몰딩 좌'))
    expect(line).toHaveTextContent('주문 300개 = 재고에서 예약 100개 + 새로 만들 것 200개')
    expect(line).toHaveTextContent('준비되는 날 2026-12-13 (1일 늦음)')
    const table = within(line).getByRole('table', { name: 'SO-1 줄 1의 작업지시' })
    expect(within(table).getAllByRole('columnheader').map((header) => header.textContent)).toEqual([
      '설비',
      '금형 / 받침대',
      '만드는 것',
      '수량',
      '시작',
      '끝',
    ])
    expect(cellsOf(within(table).getAllByRole('row')[1])).toEqual([
      'eq03',
      'M-01',
      'S-LH 몰딩 좌 성형품',
      '312개',
      '2026-12-11 06:00',
      '2026-12-11 14:20',
    ])
    expect(within(card).getByText(/SO-2 줄 1: 쓸 수 있는 금형이 없습니다/)).toBeInTheDocument()
  })

  it('품목 이름을 찾지 못하면 코드만 보인다', async () => {
    // given: 기준정보를 묻는 요청이 500 으로 실패한다
    const calls = mockFetch({ 'GET /api/game-clock/confirmation': { body: plan } })

    // when
    renderWithProviders(<ConfirmationCard />)

    // then: 실패한 답이 화면에 닿은 뒤에도 코드만 남는다
    const table = await screen.findByRole('table', { name: 'SO-1 줄 1의 작업지시' })
    await waitFor(() => expect(calls.map((call) => call.path)).toContain('/api/master/items'))
    expect(await screen.findByRole('alert')).toHaveTextContent('GET /api/master/items')
    expect(cellsOf(within(table).getAllByRole('row')[1])[2]).toBe('S-LH')
    expect(within(screen.getByRole('listitem', { name: 'SO-1 줄 1' })).getByText(/· F-LH$/)).toBeInTheDocument()
  })

  it('계획한 줄에 속하지 않은 작업지시는 이어서 가는 것으로 따로 보인다', async () => {
    // given: 어제 계획한 SO-9 의 작업지시도 끝나지 않아 함께 설비로 간다
    mockFetch({ 'GET /api/game-clock/confirmation': { body: plan }, ...items })

    // when
    renderWithProviders(<ConfirmationCard />)

    // then: 어느 주문의 것인지 칸이 하나 더 있다
    const others = await screen.findByRole('table', { name: '이어서 가는 작업지시' })
    expect(within(others).getAllByRole('columnheader')[0]).toHaveTextContent('주문')
    expect(cellsOf(within(others).getAllByRole('row')[1])).toEqual([
      'SO-9 줄 2',
      'eq05',
      'M-02',
      'S-RH',
      '100개',
      '2026-12-10 06:00',
      '2026-12-10 08:00',
    ])
  })

  it('core 를 다시 켜 줄의 목록이 없으면 남긴 말을 보인다', async () => {
    // given
    mockFetch({ 'GET /api/game-clock/confirmation': { body: empty }, ...items })

    // when
    renderWithProviders(<ConfirmationCard />)

    // then
    expect(await screen.findByRole('dialog')).toHaveTextContent('계획 1줄, 건너뜀 1줄')
  })

  it('출하면 보낸 줄과 모자라서 못 보낸 줄을 보인다 (CNF-01-2)', async () => {
    // given
    const shipment: Confirmation = {
      ...empty,
      jobType: 'SHIPMENT',
      dueAt: '2026-12-10T06:00:00',
      shipped: [{ orderNo: 'SO-1', lineNo: 1, shipmentNo: 'SH-1', qty: 100 }],
      short: [{ orderNo: 'SO-4', lineNo: 1, shortQty: 20 }],
    }
    mockFetch({ 'GET /api/game-clock/confirmation': { body: shipment }, ...items })

    // when
    renderWithProviders(<ConfirmationCard />)

    // then
    const card = await screen.findByRole('dialog', { name: '12-10 06:00 출하 확인' })
    expect(card).toHaveTextContent('SO-1 줄 1 100개 보냄 (SH-1)')
    expect(card).toHaveTextContent('SO-4 줄 1 20개 모자라 못 보냄')
  })

  it('확인을 누르면 confirm 을 부르고 카드를 닫는다 (CNF-02-1)', async () => {
    // given
    let waiting = true
    const calls = mockFetch({
      'GET /api/game-clock/confirmation': () => (waiting ? { body: plan } : { status: 204, body: undefined }),
      ...items,
      'POST /api/game-clock/confirmation/confirm': () => {
        waiting = false
        return { body: running }
      },
    })
    renderWithProviders(<ConfirmationCard />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '확인' }))

    // then
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(calls.map((call) => `${call.method} ${call.path}`)).toContain('POST /api/game-clock/confirmation/confirm')
  })

  it('기다리는 것이 없으면(204) 아무것도 띄우지 않는다', async () => {
    // given
    const calls = mockFetch({ 'GET /api/game-clock/confirmation': { status: 204, body: undefined } })

    // when
    renderWithProviders(<ConfirmationCard />)

    // then
    await waitFor(() => expect(calls).toHaveLength(1))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })

  it('이미 다른 창에서 확인해 404 가 오면 그 이유를 보인다', async () => {
    // given
    mockFetch({
      'GET /api/game-clock/confirmation': { body: plan },
      ...items,
      'POST /api/game-clock/confirmation/confirm': {
        status: 404,
        body: { code: 'GAME_CLOCK_NO_CONFIRMATION_WAITING', message: '확인을 기다리는 계획이나 출하가 없습니다', details: [] },
      },
    })
    renderWithProviders(<ConfirmationCard />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '확인' }))

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('확인을 기다리는 계획이나 출하가 없습니다')
  })
})
