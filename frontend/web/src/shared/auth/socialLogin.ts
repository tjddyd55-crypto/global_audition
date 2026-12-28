export type SocialProvider = 'GOOGLE' | 'APPLE' | 'FACEBOOK'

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
export const FACEBOOK_SDK_VERSION = 'v25.0'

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

export function facebookAppId(): string {
  return (process.env.NEXT_PUBLIC_FACEBOOK_APP_ID ?? '').trim()
}

export function loadSocialProviderScripts(): Promise<void> {
  if (typeof document === 'undefined') return Promise.resolve()
  const loads: Promise<void>[] = []
  if (googleClientId()) loads.push(loadScript('https://accounts.google.com/gsi/client', 'google-gsi'))
  if (appleClientId()) {
    loads.push(loadScript('https://appleid.cdn-apple.com/appleauth/static/jsapi/appleid/1/en_US/appleid.auth.js', 'apple-id'))
  }
  if (facebookAppId()) loads.push(loadFacebookSdk(facebookAppId()))
  return Promise.all(loads).then(() => undefined)
}

export async function ensureSocialProviderSdk(provider: SocialProvider): Promise<void> {
  await loadSocialProviderScripts()
  await waitFor(() => sdkReady(provider), 8000)
}

function sdkReady(provider: SocialProvider): boolean {
  if (typeof window === 'undefined') return false
  if (provider === 'GOOGLE') {
    return Boolean((window as unknown as { google?: { accounts?: { id?: unknown } } }).google?.accounts?.id)
  }
  if (provider === 'APPLE') {
    return Boolean((window as unknown as { AppleID?: { auth?: unknown } }).AppleID?.auth)
  }
  return Boolean((window as unknown as { FB?: unknown }).FB)
}

function waitFor(ready: () => boolean, timeoutMs: number): Promise<void> {
  if (ready()) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const started = Date.now()
    const tick = () => {
      if (ready()) {
        resolve()
        return
      }
      if (Date.now() - started > timeoutMs) {
        reject(new Error('SOCIAL_SDK_LOAD_TIMEOUT'))
        return
      }
      window.setTimeout(tick, 50)
    }
    tick()
  })
}

function loadFacebookSdk(appId: string): Promise<void> {
  initFacebookSdk(appId)
  return loadScript('https://connect.facebook.net/en_US/sdk.js', 'facebook-jssdk').then(() => {
    initFacebookSdk(appId)
  })
}

function initFacebookSdk(appId: string): void {
  const facebookWindow = window as unknown as {
    fbAsyncInit?: () => void
    FB?: { init: (config: Record<string, unknown>) => void }
  }
  facebookWindow.fbAsyncInit = () => {
    facebookWindow.FB?.init({
      appId,
      cookie: false,
      xfbml: false,
      version: FACEBOOK_SDK_VERSION,
    })
  }
  if (facebookWindow.FB) facebookWindow.fbAsyncInit()
}

function loadScript(src: string, id: string): Promise<void> {
  const existing = document.getElementById(id) as HTMLScriptElement | null
  if (existing) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.id = id
    script.src = src
    script.async = true
    script.addEventListener('load', () => {
      script.dataset.loaded = 'true'
      resolve()
    }, { once: true })
    script.addEventListener('error', () => reject(new Error('SOCIAL_SDK_LOAD_FAILED')), { once: true })
    document.head.appendChild(script)
  })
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
