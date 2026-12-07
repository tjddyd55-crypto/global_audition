/**
 * 언어 코드(ko, zh-TW 등)를 화면 언어로 된 이름으로 바꾼다. 예: ('ko','ko') → '한국어', ('ko','en') → 'Korean'.
 * Intl.DisplayNames 를 쓰고, 지원하지 않거나 모르는 코드면 코드를 그대로 돌려준다(빈 칸 대신).
 */
export function languageDisplayName(code: string | null | undefined, uiLocale: string): string {
  const raw = (code ?? '').trim()
  if (!raw) return ''
  try {
    const names = new Intl.DisplayNames([uiLocale, 'en'], { type: 'language', fallback: 'code' })
    return names.of(raw) ?? raw
  } catch {
    return raw
  }
}
