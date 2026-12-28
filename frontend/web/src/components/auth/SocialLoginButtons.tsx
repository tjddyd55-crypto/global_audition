'use client'

import { useEffect, useState } from 'react'
import { useTranslations } from 'next-intl'
import { useRouter } from '@/i18n.config'
import { authApi } from '@/shared/api/auth'
import {
  appleClientId,
  googleClientId,
  saveSocialSignupDraft,
  type SocialProvider,
} from '@/shared/auth/socialLogin'

declare global {
  interface Window {
    google?: {
      accounts: {
        id: {
          initialize: (config: { client_id: string; callback: (response: { credential?: string }) => void }) => void
          prompt: () => void
          renderButton: (parent: HTMLElement, options: Record<string, unknown>) => void
        }
      }
    }
    AppleID?: {
      auth: {
        init: (config: Record<string, unknown>) => void
        signIn: () => Promise<{
          authorization?: { id_token?: string }
          user?: { name?: { firstName?: string; lastName?: string }; email?: string }
        }>
      }
    }
  }
}

export default function SocialLoginButtons({ nextPath }: { nextPath?: string | null }) {
  const t = useTranslations('auth')
  const router = useRouter()
  const googleId = googleClientId()
  const appleId = appleClientId()
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (googleId) loadScript('https://accounts.google.com/gsi/client', 'google-gsi')
    if (appleId) loadScript('https://appleid.cdn-apple.com/appleauth/static/jsapi/appleid/1/en_US/appleid.auth.js', 'apple-id')
  }, [googleId, appleId])

  if (!googleId && !appleId) return null

  const finish = async (provider: SocialProvider, idToken: string, extra?: { nonce?: string; fullName?: string | null }) => {
    setBusy(true)
    setError(null)
    try {
      const result = await authApi.socialLogin({ provider, idToken, nonce: extra?.nonce, fullName: extra?.fullName })
      if (result.status === 'AUTHENTICATED' && result.session?.token) {
        await authApi.me()
        const dest = nextPath && nextPath.startsWith('/') ? nextPath : '/auditions'
        window.location.assign(dest)
        return
      }
      if (result.status === 'SIGNUP_REQUIRED' && result.signupTicket && result.email) {
        saveSocialSignupDraft({
          signupTicket: result.signupTicket,
          email: result.email,
          name: result.name ?? extra?.fullName ?? null,
          privateRelay: Boolean(result.privateRelay),
          provider,
        })
        router.push('/social-signup')
        return
      }
      setError(t('socialLoginFailed'))
    } catch {
      setError(t('socialLoginFailed'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="mt-4 space-y-2" data-testid="social-login">
      <p className="text-center text-xs text-neutral-500">{t('or')}</p>
      {googleId ? (
        <button
          type="button"
          disabled={busy}
          className="w-full rounded-md border border-neutral-300 bg-white py-2 text-sm font-medium text-neutral-800 disabled:opacity-60"
          onClick={() => promptGoogle(googleId, (token) => void finish('GOOGLE', token))}
        >
          {t('continueWithGoogle')}
        </button>
      ) : null}
      {appleId ? (
        <button
          type="button"
          disabled={busy}
          className="w-full rounded-md bg-black py-2 text-sm font-medium text-white disabled:opacity-60"
          onClick={() => void promptApple(appleId, (token, fullName) => void finish('APPLE', token, { fullName }))}
        >
          {t('continueWithApple')}
        </button>
      ) : null}
      {error ? <p className="text-center text-xs text-red-600">{error}</p> : null}
    </div>
  )
}

function loadScript(src: string, id: string) {
  if (document.getElementById(id)) return
  const script = document.createElement('script')
  script.id = id
  script.src = src
  script.async = true
  document.head.appendChild(script)
}

function promptGoogle(clientId: string, onToken: (token: string) => void) {
  const start = () => {
    if (!window.google?.accounts.id) {
      window.setTimeout(start, 150)
      return
    }
    window.google.accounts.id.initialize({
      client_id: clientId,
      callback: (response) => {
        if (response.credential) onToken(response.credential)
      },
    })
    window.google.accounts.id.prompt()
  }
  start()
}

async function promptApple(clientId: string, onToken: (token: string, fullName: string | null) => void) {
  const start = async () => {
    if (!window.AppleID?.auth) {
      window.setTimeout(() => void start(), 150)
      return
    }
    window.AppleID.auth.init({
      clientId,
      scope: 'name email',
      redirectURI: window.location.origin,
      usePopup: true,
    })
    const result = await window.AppleID.auth.signIn()
    const token = result.authorization?.id_token
    if (!token) return
    const fullName = [result.user?.name?.firstName, result.user?.name?.lastName].filter(Boolean).join(' ')
    onToken(token, fullName || null)
  }
  await start()
}
