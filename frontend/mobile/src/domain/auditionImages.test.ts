import { detailCoverAspect, DETAIL_COVER_MIN_ASPECT, isRenderablePosterUri, POSTER_ASPECT } from './auditionImages'

describe('isRenderablePosterUri', () => {
  it('rejects the web-only relative svg placeholder and other relative paths', () => {
    expect(isRenderablePosterUri('/audition-cover-placeholder.svg')).toBe(false)
    expect(isRenderablePosterUri('images/cover.jpg')).toBe(false)
    expect(isRenderablePosterUri('')).toBe(false)
    expect(isRenderablePosterUri(null)).toBe(false)
  })

  it('rejects absolute svg urls (RN Image cannot draw svg)', () => {
    expect(isRenderablePosterUri('https://cdn.test/a/cover.svg')).toBe(false)
    expect(isRenderablePosterUri('https://cdn.test/a/cover.SVG?v=1')).toBe(false)
    expect(isRenderablePosterUri('data:image/svg+xml;base64,AAAA')).toBe(false)
  })

  it('keeps normal raster urls (R2, unsplash)', () => {
    expect(isRenderablePosterUri('https://pub-x.r2.dev/auditions/a.png')).toBe(true)
    expect(isRenderablePosterUri('https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4')).toBe(true)
    expect(isRenderablePosterUri('data:image/png;base64,AAAA')).toBe(true)
  })
})

describe('detailCoverAspect', () => {
  it('keeps the real ratio so a 3:4 poster is not cropped', () => {
    expect(detailCoverAspect(1200, 1600)).toBeCloseTo(0.75)
    expect(detailCoverAspect(1920, 1080)).toBeCloseTo(16 / 9)
  })
  it('caps very tall images and falls back when size is unknown', () => {
    expect(detailCoverAspect(100, 1000)).toBe(DETAIL_COVER_MIN_ASPECT)
    expect(detailCoverAspect(undefined, 100)).toBe(POSTER_ASPECT)
    expect(detailCoverAspect(0, 0)).toBe(POSTER_ASPECT)
  })
})
