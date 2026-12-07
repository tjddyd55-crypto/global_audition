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

/** 한 장씩 넘기는 스냅 간격: 카드 폭은 화면의 약 82%(다음 카드가 살짝 보이게), 최대 360. */
export function carouselCardWidth(screenWidth: number): number {
  return Math.round(Math.min(360, Math.max(240, screenWidth * 0.82)))
}
