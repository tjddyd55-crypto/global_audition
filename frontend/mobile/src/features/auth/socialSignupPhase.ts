import type { SocialSignupDraft } from './socialAuth'

export type SocialSignupPhase = 'recovery' | 'expired' | 'form'

/** 복구 코드는 가입 초안보다 먼저 보여 준다. 초안을 지운 뒤에도 한 번 표시해야 한다. */
export function socialSignupPhase(
  issuedCode: string | null,
  draft: SocialSignupDraft | null,
): SocialSignupPhase {
  if (issuedCode) return 'recovery'
  if (!draft) return 'expired'
  return 'form'
}
