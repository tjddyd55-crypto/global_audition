import type { AuditionDto, AuditionImages } from '../api/types'

const RESIZE_KEYS = new Set(['w', 'width', 'h', 'height', 'resize', 'q', 'quality', 'fm', 'format', 'fit', 'dpr'])

export function stripImageUrlResizeParams(url: string): string {
  const trimmed = url.trim()
  if (!trimmed || trimmed.startsWith('data:') || trimmed.startsWith('blob:')) return trimmed
  try {
    const parsed = new URL(trimmed)
    for (const key of [...parsed.searchParams.keys()]) {
      if (RESIZE_KEYS.has(key.toLowerCase()) || /^[wh]_/i.test(key)) {
        parsed.searchParams.delete(key)
      }
    }
    return `${parsed.origin}${parsed.pathname}${parsed.search}`
  } catch {
    return trimmed
  }
}

export function auditionListImageUrl(images?: AuditionImages | null): string {
  const raw = (images?.original || images?.medium || images?.thumb || '').trim()
  return stripImageUrlResizeParams(raw)
}

export function auditionDetailImageUrl(images?: AuditionImages | null): string {
  return auditionListImageUrl(images)
}

export function auditionHeadlineTitle(audition: Pick<AuditionDto, 'displayTitle' | 'title'>): string {
  return audition.displayTitle?.trim() || audition.title
}

export const POSTER_ASPECT = 16 / 9

/**
 * 앱 <Image> 가 실제로 그릴 수 있는 커버 URL 인지.
 * - 웹 전용 상대 경로(`/audition-cover-placeholder.svg` 등)는 앱에서 회색 빈 칸이 된다.
 * - RN Image 는 SVG 를 그리지 못한다.
 * 그릴 수 없으면 앱 자체 placeholder 를 보여 준다. (DB 데이터는 건드리지 않는다)
 */
export function isRenderablePosterUri(uri?: string | null): boolean {
  const value = uri?.trim() ?? ''
  if (!value) return false
  if (/^data:image\/svg/i.test(value)) return false
  if (/^data:image\//i.test(value)) return true
  let parsed: URL
  try {
    parsed = new URL(value)
  } catch {
    return false
  }
  if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:' && parsed.protocol !== 'file:') return false
  if (/\.svgz?$/i.test(parsed.pathname)) return false
  return true
}

/** 상세 커버가 화면을 지나치게 차지하지 않도록 허용하는 가장 세로로 긴 비율(가로/세로). 3:4 포스터는 그대로 들어간다. */
export const DETAIL_COVER_MIN_ASPECT = 0.6

/**
 * 상세 커버 프레임 비율. 원본 크기를 알면 그 비율(자르지 않음), 모르면 기본 포스터 비율.
 * 너무 긴 이미지는 DETAIL_COVER_MIN_ASPECT 프레임 안에 레터박스로 넣는다.
 */
export function detailCoverAspect(width?: number | null, height?: number | null): number {
  if (!width || !height || width <= 0 || height <= 0) return POSTER_ASPECT
  return Math.max(DETAIL_COVER_MIN_ASPECT, width / height)
}
