import { getRuntimeLocale } from './runtime'

import { formatCount } from '../../../web/src/shared/money/currency'

export { formatCount, formatUsdAmount } from '../../../web/src/shared/money/currency'

/** 화면 숫자(포인트·크레딧·건수) 천 단위 구분 — 현재 앱 로케일. ID·연도·전화번호에는 쓰지 않는다. */
export function formatNum(value: number | string | null | undefined): string {
  return formatCount(value ?? 0, getRuntimeLocale())
}

export const SETTLEMENT_CURRENCY = 'USD'

/** 사용자 표시: `$10` 정수 달러만. `$10.00` / 센트 / float 금지. */
export function formatWholeUsd(amount: number): string {
  const n = Number.isFinite(amount) ? Math.round(amount) : 0
  return `$${formatCount(n, 'en')}`
}

/** Web `formatCurrency` 와 동일 계약: 정수 USD major unit. */
export function formatUsd(amount: number, _locale = getRuntimeLocale()): string {
  return formatWholeUsd(amount)
}
