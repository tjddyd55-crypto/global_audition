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
  it('fills the content width with a single card', () => {
    expect(carouselCardWidth(380, 1)).toBe(380)
    expect(carouselCardWidth(380, 0)).toBe(380)
  })
  it('leaves exactly gap + peek for the next card when there are more', () => {
    expect(carouselCardWidth(380, 2)).toBe(380 - 12 - 40)
    expect(carouselCardWidth(380, 10, 12, 40) + 12 + 40).toBe(380)
  })
})
