/** 홈 오디션 캐러셀: 마감 임박이 있으면 그것을, 없으면 최신 공개 오디션을 보여 준다. */
export const HOME_CAROUSEL_LIMIT = 10

export type HomeCarouselPick<T> = { kind: 'closingSoon' | 'latest'; items: T[] }

export function pickHomeAuditions<T extends { id: string }>(
  closingSoon: readonly T[] | undefined,
  latest: readonly T[] | undefined,
  limit = HOME_CAROUSEL_LIMIT,
): HomeCarouselPick<T> {
  const unique = (rows: readonly T[] | undefined) => {
    const seen = new Set<string>()
    return (rows ?? []).filter((row) => (seen.has(row.id) ? false : (seen.add(row.id), true))).slice(0, limit)
  }
  const closing = unique(closingSoon)
  return closing.length > 0 ? { kind: 'closingSoon', items: closing } : { kind: 'latest', items: unique(latest) }
}

export const CAROUSEL_PEEK = 40

/**
 * 캐러셀 카드 폭. 카드가 1장이면 콘텐츠 폭을 꽉 채우고(오른쪽 빈 공간 없음),
 * 2장 이상이면 다음 카드가 오른쪽 끝에 {@link CAROUSEL_PEEK}만큼 보이도록 맞춘다.
 */
export function carouselCardWidth(contentWidth: number, count: number, gap = 12, peek = CAROUSEL_PEEK): number {
  const full = Math.max(0, Math.round(contentWidth))
  if (count <= 1) return full
  return Math.max(Math.min(full, 200), full - gap - peek)
}
