import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { ResetButton } from './ResetButton'

const restarted = { gameTime: '2026-12-01T04:00:00', paused: true, speed: 60 }

describe('ResetButton', () => {
  it('초기화를 끈 환경이면 버튼을 보이지 않는다', async () => {
    // given: RST-01-2
    const calls = mockFetch({ 'GET /api/game-clock/reset': { body: { enabled: false } } })

    // when
    renderWithProviders(<ResetButton />)

    // then: 답을 받은 뒤에도 버튼이 없다
    await waitFor(() => expect(calls).toHaveLength(1))
    await new Promise((resolve) => setTimeout(resolve, 0))
    expect(screen.queryByRole('button', { name: '처음으로' })).not.toBeInTheDocument()
  })

  it('누르면 무엇이 지워지는지 확인 창을 띄우고 취소하면 아무것도 부르지 않는다', async () => {
    // given: RST-07
    const calls = mockFetch({ 'GET /api/game-clock/reset': { body: { enabled: true } } })
    renderWithProviders(<ResetButton />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '처음으로' }))

    // then
    const dialog = screen.getByRole('dialog')
    expect(dialog).toHaveTextContent('수주, 생산오더, 작업지시, 사이클, 실적, 재고, 출하')
    expect(dialog).toHaveTextContent('12-01 04:00')
    await userEvent.click(screen.getByRole('button', { name: '취소' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(calls.map((call) => call.method)).not.toContain('POST')
  })

  it('확인하면 core 에 초기화를 부르고 창을 닫는다', async () => {
    // given: RST-01-1
    const calls = mockFetch({
      'GET /api/game-clock/reset': { body: { enabled: true } },
      'POST /api/game-clock/reset': { body: restarted },
    })
    renderWithProviders(<ResetButton />)
    await userEvent.click(await screen.findByRole('button', { name: '처음으로' }))

    // when
    await userEvent.click(screen.getByRole('button', { name: '되돌리기' }))

    // then
    expect(calls.map((call) => `${call.method} ${call.path}`)).toContain('POST /api/game-clock/reset')
    expect(await screen.findByRole('button', { name: '처음으로' })).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  })

  it('경계의 일이 도는 중이라 거절하면 core 의 메시지를 보인다', async () => {
    // given: RST-06-1
    mockFetch({
      'GET /api/game-clock/reset': { body: { enabled: true } },
      'POST /api/game-clock/reset': {
        status: 409,
        body: {
          code: 'GAME_CLOCK_BOUNDARY_RUNNING',
          message: '계획이나 마감, 출하가 도는 중입니다. 잠시 뒤에 다시 해 주세요',
          details: [],
        },
      },
    })
    renderWithProviders(<ResetButton />)
    await userEvent.click(await screen.findByRole('button', { name: '처음으로' }))

    // when
    await userEvent.click(screen.getByRole('button', { name: '되돌리기' }))

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('계획이나 마감, 출하가 도는 중입니다')
  })
})
