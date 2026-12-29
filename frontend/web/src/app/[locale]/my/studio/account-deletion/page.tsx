'use client'

import * as React from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { useRouter } from '@/i18n.config'
import { accountDeletionApi } from '@/shared/api/accountDeletion'
import { useAuthStore } from '@/shared/auth/authStore'
import { CARD_BASE, INPUT_BASE, TEXT_SUB, TITLE_PAGE } from '@/shared/ui/specClasses'
import { formatCount } from '@/shared/money/currency'
import { appleClientId, ensureSocialProviderSdk, facebookAppId, googleClientId, loadSocialProviderScripts } from '@/shared/auth/socialLogin'
import { SocialBrandButton } from '@/components/auth/SocialBrandButton'

const CONFIRM_PHRASE = 'DELETE'

export default function AccountDeletionPage() {
  const t = useTranslations('accountDeletion')
  const router = useRouter()
  const clearAuth = useAuthStore((s) => s.clearAuth)
  const eligibility = useQuery({
    queryKey: ['me', 'account-deletion', 'eligibility'],
    queryFn: accountDeletionApi.eligibility,
  })
  const [password, setPassword] = React.useState('')
  const [forfeit, setForfeit] = React.useState(false)
  const [confirm, setConfirm] = React.useState('')
  const [error, setError] = React.useState<string | null>(null)
  const [socialIdToken, setSocialIdToken] = React.useState('')
  const [socialProvider, setSocialProvider] = React.useState<'GOOGLE' | 'APPLE' | 'FACEBOOK' | ''>('')
  const passwordRequired = eligibility.data?.passwordRequired !== false

  React.useEffect(() => {
    if (eligibility.data?.passwordRequired === false) void loadSocialProviderScripts()
  }, [eligibility.data?.passwordRequired])

  const remove = useMutation({
    mutationFn: () =>
      accountDeletionApi.delete({
        currentPassword: password,
        agreeCreditForfeit: forfeit,
        confirmPhrase: confirm,
        socialProvider: socialProvider || undefined,
        socialIdToken: socialIdToken || undefined,
      }),
    onSuccess: () => {
      clearAuth()
      router.replace('/login')
    },
    onError: () => setError(t('failed')),
  })

  const blockers = eligibility.data?.blockers ?? []

  return (
    <div className="flex max-w-2xl flex-col gap-4" data-testid="account-deletion-page">
      <h2 className={TITLE_PAGE}>{t('title')}</h2>
      <p className={TEXT_SUB}>{t('intro')}</p>
      {blockers.length > 0 ? (
        <ul className="list-disc space-y-1 pl-5 text-sm text-amber-800">
          {blockers.map((b) => (
            <li key={b}>{b}</li>
          ))}
        </ul>
      ) : null}
      {eligibility.data?.creditForfeitRequired ? (
        <label className="flex gap-2 text-sm">
          <input type="checkbox" checked={forfeit} onChange={(e) => setForfeit(e.target.checked)} data-testid="forfeit-consent" />
          {t('forfeitCredits', { balance: formatCount(eligibility.data.creditBalance) })}
        </label>
      ) : null}
      {passwordRequired ? (
      <label className="text-sm font-medium">
        {t('password')}
        <input
          className={INPUT_BASE}
          type="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          data-testid="deletion-password"
        />
      </label>
      ) : (
        <div className="space-y-2 text-sm">
          <p>{t('socialReauthHint')}</p>
          {googleClientId() ? (
            <SocialBrandButton
              provider="GOOGLE"
              label={t('socialReauthGoogle')}
              onClick={() => void promptGoogleReauth(setSocialProvider, setSocialIdToken)}
            />
          ) : null}
          {appleClientId() ? (
            <SocialBrandButton
              provider="APPLE"
              label={t('socialReauthApple')}
              onClick={() => void promptAppleReauth(setSocialProvider, setSocialIdToken)}
            />
          ) : null}
          {facebookAppId() ? (
            <SocialBrandButton
              provider="FACEBOOK"
              label={t('socialReauthFacebook')}
              onClick={() => void promptFacebookReauth(setSocialProvider, setSocialIdToken)}
            />
          ) : null}
          {socialIdToken ? <p>{t('socialReauthDone')}</p> : null}
        </div>
      )}
      <label className="text-sm font-medium">
        {t('confirmPhrase', { phrase: CONFIRM_PHRASE })}
        <input className={INPUT_BASE} value={confirm} onChange={(e) => setConfirm(e.target.value)} data-testid="deletion-confirm" />
      </label>
      <p className="text-xs text-neutral-500">{t('policyNote')}</p>
      <button
        type="button"
        disabled={
          !eligibility.data?.allowed ||
          remove.isPending ||
          (passwordRequired ? !password : !socialIdToken) ||
          confirm.toUpperCase() !== CONFIRM_PHRASE ||
          (eligibility.data.creditForfeitRequired && !forfeit)
        }
        className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
        data-testid="deletion-submit"
        onClick={() => {
          setError(null)
          if (!window.confirm(t('finalConfirm'))) return
          remove.mutate()
        }}
      >
        {t('submit')}
      </button>
      {error ? <p className="text-sm text-red-600">{error}</p> : null}
    </div>
  )
}

async function promptGoogleReauth(
  setProvider: (value: 'GOOGLE' | 'APPLE' | 'FACEBOOK' | '') => void,
  setToken: (value: string) => void,
) {
  await ensureSocialProviderSdk('GOOGLE')
  const google = (window as unknown as { google?: { accounts: { id: { initialize: (c: unknown) => void; prompt: () => void } } } }).google
  if (!google?.accounts.id) return
  google.accounts.id.initialize({
    client_id: googleClientId(),
    callback: (response: { credential?: string }) => {
      if (response.credential) {
        setProvider('GOOGLE')
        setToken(response.credential)
      }
    },
  })
  google.accounts.id.prompt()
}

async function promptAppleReauth(
  setProvider: (value: 'GOOGLE' | 'APPLE' | 'FACEBOOK' | '') => void,
  setToken: (value: string) => void,
) {
  await ensureSocialProviderSdk('APPLE')
  const AppleID = (window as unknown as { AppleID?: { auth: { init: (c: unknown) => void; signIn: () => Promise<{ authorization?: { id_token?: string } }> } } }).AppleID
  if (!AppleID?.auth) return
  AppleID.auth.init({ clientId: appleClientId(), scope: 'name email', redirectURI: window.location.origin, usePopup: true })
  const result = await AppleID.auth.signIn()
  if (result.authorization?.id_token) {
    setProvider('APPLE')
    setToken(result.authorization.id_token)
  }
}

async function promptFacebookReauth(
  setProvider: (value: 'GOOGLE' | 'APPLE' | 'FACEBOOK' | '') => void,
  setToken: (value: string) => void,
) {
  await ensureSocialProviderSdk('FACEBOOK')
  const FB = (window as unknown as {
    FB?: {
      login: (
        callback: (response: { authResponse?: { accessToken?: string; authenticationToken?: string } }) => void,
        options?: { scope?: string },
      ) => void
    }
  }).FB
  if (!FB) return
  FB.login((response) => {
    const token = response.authResponse?.accessToken || response.authResponse?.authenticationToken
    if (!token) return
    setProvider('FACEBOOK')
    setToken(token)
  }, { scope: 'email,public_profile' })
}