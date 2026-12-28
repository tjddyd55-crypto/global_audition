import * as Google from 'expo-auth-session/providers/google'
import * as WebBrowser from 'expo-web-browser'
import { useRouter } from 'expo-router'
import { useEffect, useState } from 'react'
import { Text } from 'react-native'
import { useTranslation } from 'react-i18next'
import { Button } from '../../ui/Button'
import { colors } from '../../theme/tokens'
import {
  appleSignInAvailable,
  googleClientIds,
  googleSignInConfigured,
  requestAppleIdentity,
  saveSocialSignupDraft,
  socialLogin,
  type SocialProvider,
} from './socialAuth'

WebBrowser.maybeCompleteAuthSession()

type SessionHandler = (session: { token: string; role: string; userId: string; email?: string; nickname?: string }) => Promise<void>

export function SocialLoginButtons({ onAuthenticated }: { onAuthenticated: SessionHandler }) {
  const { t } = useTranslation()
  const router = useRouter()
  const googleReady = googleSignInConfigured()
  const [appleReady, setAppleReady] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    void appleSignInAvailable().then(setAppleReady)
  }, [])

  const finish = async (provider: SocialProvider, idToken: string, extra?: { nonce?: string; fullName?: string | null }) => {
    setBusy(true)
    setError(null)
    try {
      const result = await socialLogin({ provider, idToken, nonce: extra?.nonce, fullName: extra?.fullName })
      if (result.status === 'AUTHENTICATED' && result.session?.token) {
        await onAuthenticated(result.session)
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
        router.push('/(auth)/social-signup')
        return
      }
      setError(t('auth.socialLoginFailed'))
    } catch {
      setError(t('auth.socialLoginFailed'))
    } finally {
      setBusy(false)
    }
  }

  if (!googleReady && !appleReady) return null

  return (
    <>
      {googleReady ? <GoogleSignInButton busy={busy} onToken={(idToken) => finish('GOOGLE', idToken)} /> : null}
      {appleReady ? (
        <Button
          label={t('auth.continueWithApple')}
          variant="secondary"
          loading={busy}
          onPress={() => {
            void requestAppleIdentity()
              .then((apple) => finish('APPLE', apple.idToken, { nonce: apple.nonce, fullName: apple.fullName }))
              .catch(() => setError(t('auth.socialLoginFailed')))
          }}
        />
      ) : null}
      {error ? <Text style={{ color: colors.dangerText }}>{error}</Text> : null}
    </>
  )
}

function GoogleSignInButton({ busy, onToken }: { busy: boolean; onToken: (idToken: string) => Promise<void> }) {
  const { t } = useTranslation()
  const ids = googleClientIds()
  const [, googleResponse, promptGoogle] = Google.useIdTokenAuthRequest({
    webClientId: ids.web || undefined,
    iosClientId: ids.ios || undefined,
    androidClientId: ids.android || undefined,
  })

  useEffect(() => {
    if (googleResponse?.type !== 'success') return
    const idToken = googleResponse.params.id_token
    if (idToken) void onToken(idToken)
  }, [googleResponse, onToken])

  return (
    <Button
      label={t('auth.continueWithGoogle')}
      variant="secondary"
      loading={busy}
      onPress={() => {
        void promptGoogle()
      }}
    />
  )
}

export function GoogleDeletionReauth({ onToken }: { onToken: (idToken: string) => void }) {
  const { t } = useTranslation('accountDeletion')
  const ids = googleClientIds()
  const [, googleResponse, promptGoogle] = Google.useIdTokenAuthRequest({
    webClientId: ids.web || undefined,
    iosClientId: ids.ios || undefined,
    androidClientId: ids.android || undefined,
  })

  useEffect(() => {
    if (googleResponse?.type === 'success' && googleResponse.params.id_token) {
      onToken(googleResponse.params.id_token)
    }
  }, [googleResponse, onToken])

  return <Button label={t('socialReauthGoogle')} variant="secondary" onPress={() => { void promptGoogle() }} />
}
