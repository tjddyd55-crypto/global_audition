import { parseInviteCode } from '../../../web/src/shared/audition/points'

let remembered: string | undefined

export function rememberInviteCode(raw?: string | null) {
  remembered = parseInviteCode(raw) ?? remembered
}

export function readRememberedInviteCode(): string | undefined {
  return remembered
}
