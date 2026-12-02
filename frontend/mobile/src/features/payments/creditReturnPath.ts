/** 오디션 지원 화면 등으로만 복귀 허용 (오픈 리다이렉트 방지). */
export function parseCreditReturnPath(raw: string | string[] | undefined): string | null {
  const value = Array.isArray(raw) ? raw[0] : raw
  if (!value) return null
  try {
    const decoded = decodeURIComponent(value)
    if (/^\/auditions\/[^/]+\/apply$/.test(decoded)) {
      return decoded
    }
  } catch {
    return null
  }
  return null
}