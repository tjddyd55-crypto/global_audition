import { takeFreshAuthResponse } from './consumeAuthResponse'

describe('takeFreshAuthResponse', () => {
  it('returns a new response once and ignores the same object on later renders', () => {
    const consumed = { current: null as { type: string } | null }
    const first = { type: 'success' }
    expect(takeFreshAuthResponse(consumed, first)).toBe(first)
    expect(takeFreshAuthResponse(consumed, first)).toBeNull()
    expect(takeFreshAuthResponse(consumed, first)).toBeNull()
  })

  it('accepts a later distinct response after the first one was consumed', () => {
    const consumed = { current: null as { type: string } | null }
    const first = { type: 'success' }
    const second = { type: 'success' }
    expect(takeFreshAuthResponse(consumed, first)).toBe(first)
    expect(takeFreshAuthResponse(consumed, second)).toBe(second)
    expect(takeFreshAuthResponse(consumed, second)).toBeNull()
  })

  it('ignores null responses without marking them consumed', () => {
    const consumed = { current: null as { type: string } | null }
    expect(takeFreshAuthResponse(consumed, null)).toBeNull()
    const success = { type: 'success' }
    expect(takeFreshAuthResponse(consumed, success)).toBe(success)
  })
})
