/**
 * 플랫폼 정산 표시 통화: USD.
 * Toss amount.value 는 정수 달러(major unit). Stripe 센트 변환은 레거시 전용.
 */
export const SETTLEMENT_CURRENCY = 'USD'

const INTL_BY_APP_LOCALE: Record<string, string> = {
  ko: 'ko-KR',
  en: 'en-US',
  mn: 'mn-MN',
  km: 'km-KH',
  uz: 'uz-Latn-UZ',
  ja: 'ja-JP',
  zh: 'zh-CN',
  'zh-CN': 'zh-CN',
  'zh-TW': 'zh-TW',
  es: 'es-ES',
  fr: 'fr-FR',
  de: 'de-DE',
}

export function intlLocaleFor(appLocale?: string): string {
  if (!appLocale) return 'en-US'
  return INTL_BY_APP_LOCALE[appLocale] ?? 'en-US'
}

/**
 * 화면의 건수·포인트·크레딧. 앱 언어와 무관하게 항상 쉼표 천 단위(3,000) — 사용자 확정(t267u).
 * Intl 로케일 구분자(uz·mn 공백, km 마침표)를 쓰지 않는다. CSV·원장 원값은 이 함수를 거치지 않는다.
 */
export function groupThousands(amount: number, fractionDigits = 0): string {
  const negative = amount < 0
  const [int, frac] = Math.abs(amount).toFixed(fractionDigits).split('.')
  const grouped = int.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
  return `${negative && Number(`${int}.${frac ?? 0}`) !== 0 ? '-' : ''}${grouped}${frac ? `.${frac}` : ''}`
}

export function formatCount(value: number | string | null | undefined, _appLocale = 'en'): string {
  if (value === null || value === undefined || value === '') return '—'
  const amount = typeof value === 'number' ? value : Number(String(value).replace(/,/g, ''))
  if (!Number.isFinite(amount)) return String(value)
  return groupThousands(amount, 0)
}

/**
 * 화면의 USD. 정수는 `1,234 USD`, 소수는 소수 둘째 자리 `1,234.56 USD`. 쉼표 구분 고정.
 * 결제 입력용 `$10` 정수 표기({@link formatWholeUsd})와는 따로 둔다.
 */
export function formatUsdAmount(value: number | string | null | undefined, _appLocale = 'en'): string {
  if (value === null || value === undefined || value === '') return '—'
  const amount = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(amount)) return `${value} USD`
  return `${groupThousands(amount, Number.isInteger(amount) ? 0 : 2)} USD`
}

/** 사용자 표시: `$10` 정수 달러만. `$10.00` / 센트 / float 금지. */
export function formatWholeUsd(amount: number): string {
  const n = Number.isFinite(amount) ? Math.round(amount) : 0
  return `$${groupThousands(n)}`
}

export function formatCurrency(amount: number, _locale = 'en'): string {
  return formatWholeUsd(amount)
}

/** Stripe PaymentIntent 등: USD 달러 → 센트 정수. Toss 경로에서는 사용하지 않는다. */
export function usdToStripeCents(usd: number): number {
  return Math.round((Number.isFinite(usd) ? usd : 0) * 100)
}

/** Toss / 패키지 가격: 정수 달러만. */
export function parseWholeUsdDollars(formatted: string, fallback = 0): number {
  const n = Number.parseFloat(formatted.trim().replace(/,/g, ''))
  if (!Number.isFinite(n) || n <= 0) return fallback
  if (Math.abs(n - Math.round(n)) > 1e-9) return fallback
  return Math.round(n)
}

export function isWholeUsdDollars(value: number): boolean {
  return Number.isFinite(value) && value > 0 && Math.abs(value - Math.round(value)) < 1e-9
}
