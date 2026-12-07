/**
 * 앱 내장 웹 화면은 사이트 헤더(언어 선택 포함)를 숨기므로, 웹 경로의 로케일을 앱 언어에 맞춘다.
 * - 경로 첫 세그먼트가 웹 UI 로케일일 때만 바꾼다. 로케일이 없는 경로(/admin/… 등)와 절대 URL 은 그대로 둔다.
 * - 쿼리·해시는 그대로 둔다.
 */
export function localizeWebPath(path: string | undefined, locale: string, uiLocales: readonly string[]): string | undefined {
  if (!path || !path.startsWith('/')) return path
  const cut = path.search(/[?#]/)
  const pathname = cut === -1 ? path : path.slice(0, cut)
  const rest = cut === -1 ? '' : path.slice(cut)
  const segments = pathname.split('/')
  if (segments.length < 2 || !uiLocales.includes(segments[1])) return path
  segments[1] = locale
  return `${segments.join('/')}${rest}`
}

/** 기획사 관리 화면은 정책상 고정 로케일(agencyUiLocale), 그 밖에는 앱에서 고른 언어. */
export function webLocaleFor(isAgency: boolean, appLocale: string, agencyLocale: string, uiLocales: readonly string[]): string {
  const wanted = isAgency ? agencyLocale : appLocale
  return uiLocales.includes(wanted) ? wanted : agencyLocale
}
