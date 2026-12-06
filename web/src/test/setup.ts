import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

// jsdom 은 캔버스를 그리지 못하고 부를 때마다 "Not implemented" 를 찍는다. 그림은 시험하지 않고 라벨로 본다
Object.defineProperty(HTMLCanvasElement.prototype, 'getContext', { value: () => null })
