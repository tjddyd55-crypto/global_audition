/** 기기의 IANA 시간대(예: Asia/Seoul). 읽을 수 없으면 undefined — 서버는 비워 두고 프로필에서 고른다. */
export function deviceTimezone(): string | undefined {
  try {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone
    return typeof zone === 'string' && /^[A-Za-z_]+(\/[A-Za-z0-9_+\-]+)+$|^UTC$/.test(zone) ? zone : undefined
  } catch {
    return undefined
  }
}
