export type SocialProvider = 'GOOGLE' | 'APPLE'

export type SocialLoginResult =
  | { status: 'AUTHENTICATED'; session: Record<string, unknown> }
  | {
      status: 'SIGNUP_REQUIRED'
      signupTicket: string
      email: string | null
      name: string | null
      privateRelay: boolean
      provider: SocialProvider
    }

export const SOCIAL_SIGNUP_STORAGE_KEY = 'ga.socialSignup'

export type SocialSignupDraft = {
  signupTicket: string
  email: string
  name: string | null
  privateRelay: boolean
  provider: SocialProvider
}

export function googleClientId(): string {
  return (process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID ?? '').trim()
}

export function appleClientId(): string {
  return (process.env.NEXT_PUBLIC_APPLE_CLIENT_ID ?? '').trim()
}

export function saveSocialSignupDraft(draft: SocialSignupDraft): void {
  if (typeof window === 'undefined') return
  sessionStorage.setItem(SOCIAL_SIGNUP_STORAGE_KEY, JSON.stringify(draft))
}

export function readSocialSignupDraft(): SocialSignupDraft | null {
  if (typeof window === 'undefined') return null
  const raw = sessionStorage.getItem(SOCIAL_SIGNUP_STORAGE_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as SocialSignupDraft
  } catch {
    return null
  }
}

export function clearSocialSignupDraft(): void {
  if (typeof window === 'undefined') return
  sessionStorage.removeItem(SOCIAL_SIGNUP_STORAGE_KEY)
}
