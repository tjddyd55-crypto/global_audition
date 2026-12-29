import { parseInviteCode } from '@/shared/audition/points'

const KEY = 'ga.inviteCode'

export function rememberInviteCode(raw?: string | null) {
  const code = parseInviteCode(raw)
  if (!code || typeof window === 'undefined') return
  window.sessionStorage.setItem(KEY, code)
}

export function readRememberedInviteCode(): string | undefined {
  if (typeof window === 'undefined') return undefined
  return parseInviteCode(window.sessionStorage.getItem(KEY))
}
