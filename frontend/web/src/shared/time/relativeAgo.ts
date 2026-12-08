/** '3일 전' 같은 상대 시간용 키·값(웹·앱 공용, i18n 키는 channel.ago.*). */
export type AgoUnit = 'justNow' | 'minutes' | 'hours' | 'days' | 'weeks' | 'months' | 'years'

export function relativeAgo(iso: string | null | undefined, now: Date = new Date()): { unit: AgoUnit; n: number } | null {
  if (!iso) return null
  const t = Date.parse(iso)
  if (!Number.isFinite(t)) return null
  const sec = Math.max(0, Math.floor((now.getTime() - t) / 1000))
  const min = Math.floor(sec / 60)
  if (min < 1) return { unit: 'justNow', n: 0 }
  if (min < 60) return { unit: 'minutes', n: min }
  const hr = Math.floor(min / 60)
  if (hr < 24) return { unit: 'hours', n: hr }
  const day = Math.floor(hr / 24)
  if (day < 7) return { unit: 'days', n: day }
  if (day < 30) return { unit: 'weeks', n: Math.floor(day / 7) }
  if (day < 365) return { unit: 'months', n: Math.max(1, Math.floor(day / 30)) }
  return { unit: 'years', n: Math.floor(day / 365) }
}
