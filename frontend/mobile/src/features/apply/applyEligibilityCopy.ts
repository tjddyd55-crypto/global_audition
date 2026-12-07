/** 서버 GET /me/auditions/{id}/eligibility. 공고 자격 문장에서 범위를 확실히 읽었을 때만 INELIGIBLE. */
export type ApplyEligibility = {
  status: 'ELIGIBLE' | 'INELIGIBLE' | 'UNKNOWN'
  minAge?: number | null
  maxAge?: number | null
  birthYearFrom?: number | null
  birthYearTo?: number | null
  age?: number | null
}

export const AGE_NOT_ELIGIBLE = 'AGE_NOT_ELIGIBLE'

/** 사용자에게 보여 줄 자격 범위 문구. 출생연도 범위가 있으면 그것을, 아니면 나이 범위를 쓴다. */
export function eligibilityRangeText(
  e: ApplyEligibility | undefined,
  t: (key: string, values?: Record<string, unknown>) => string,
): string {
  if (!e) return ''
  if (e.birthYearFrom != null && e.birthYearTo != null) {
    return t('apply.ageRangeBirthYears', { from: e.birthYearFrom, to: e.birthYearTo })
  }
  if (e.minAge != null || e.maxAge != null) {
    return t('apply.ageRangeAges', { min: e.minAge ?? '', max: e.maxAge ?? '' })
  }
  return ''
}

export function isIneligible(e: ApplyEligibility | undefined): boolean {
  return e?.status === 'INELIGIBLE'
}
