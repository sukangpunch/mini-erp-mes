import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { mockFetch } from '../test/fetchMock'
import { renderWithProviders } from '../test/render'
import { TopBar } from './TopBar'

const paused = { gameTime: '2026-11-23T06:00:00', paused: true, speed: 288 }
const running = { ...paused, paused: false }

describe('TopBar', () => {
  it('게임 시각과 멈춘 상태를 보인다', async () => {
    // given
    mockFetch({ 'GET /api/game-clock': { body: paused } })

    // when
    renderWithProviders(<TopBar />)

    // then
    expect(await screen.findByText('2026-11-23 06:00')).toBeInTheDocument()
    expect(screen.getByText('멈춤')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '공장 켜기' })).toBeInTheDocument()
  })

  it('멈춘 공장의 버튼을 누르면 start 를 부르고 가동 중으로 바뀐다', async () => {
    // given
    const calls = mockFetch({
      'GET /api/game-clock': { body: paused },
      'POST /api/game-clock/start': { body: running },
    })
    renderWithProviders(<TopBar />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '공장 켜기' }))

    // then
    expect(await screen.findByText('가동 중')).toBeInTheDocument()
    expect(calls.map((call) => `${call.method} ${call.path}`)).toContain('POST /api/game-clock/start')
  })

  it('따라잡는 중이라 멈추지 못하면 core 의 메시지를 보인다', async () => {
    // given
    mockFetch({
      'GET /api/game-clock': { body: running },
      'POST /api/game-clock/stop': {
        status: 422,
        body: { code: 'GAME_CLOCK_CATCHING_UP', message: '따라잡는 동안에는 공장을 멈출 수 없습니다', details: [] },
      },
    })
    renderWithProviders(<TopBar />)

    // when
    await userEvent.click(await screen.findByRole('button', { name: '공장 멈추기' }))

    // then
    expect(await screen.findByRole('alert')).toHaveTextContent('따라잡는 동안에는 공장을 멈출 수 없습니다')
  })
})
