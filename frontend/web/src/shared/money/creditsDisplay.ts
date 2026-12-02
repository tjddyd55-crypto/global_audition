import { formatCount } from './currency'

/**
 * 크레딧(포인트) 수량 표시 — 통화가 아님. 천 단위는 {@link formatCount} 와 같다.
 */
export function formatCreditsCount(n: number, locale = 'en'): string {
  return formatCount(Number.isFinite(n) ? n : 0, locale)
}

/** Paid credits the buyer will hold after a successful grant. Points are not included. */
export function expectedCreditBalance(currentCredits: number, packageCredits: number, bonusCredits = 0): number {
  const current = Number.isFinite(currentCredits) ? currentCredits : 0
  const credits = Number.isFinite(packageCredits) ? packageCredits : 0
  const bonus = Number.isFinite(bonusCredits) ? bonusCredits : 0
  return current + credits + bonus
}
