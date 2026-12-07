import { carouselCardWidth, pickHomeAuditions } from './homeCarousel'

describe('pickHomeAuditions', () => {
  const a = (id: string) => ({ id })
  it('prefers closing-soon auditions, deduped and capped', () => {
    const closing = Array.from({ length: 12 }, (_, i) => a(`c${i}`))
    const pick = pickHomeAuditions([a('c0'), ...closing], [a('l1')])
    expect(pick.kind).toBe('closingSoon')
    expect(pick.items).toHaveLength(10)
    expect(pick.items[0].id).toBe('c0')
    expect(new Set(pick.items.map((x) => x.id)).size).toBe(10)
  })
  it('falls back to the latest auditions', () => {
    expect(pickHomeAuditions([], [a('l1'), a('l2')])).toEqual({ kind: 'latest', items: [a('l1'), a('l2')] })
    expect(pickHomeAuditions(undefined, undefined)).toEqual({ kind: 'latest', items: [] })
  })
})

describe('carouselCardWidth', () => {
  it('keeps the next card peeking and stays within bounds', () => {
    expect(carouselCardWidth(412)).toBe(338)
    expect(carouselCardWidth(200)).toBe(240)
    expect(carouselCardWidth(1000)).toBe(360)
  })
})
