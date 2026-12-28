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

export function SocialLoginButtons({
  onAuthenticated,
}: {
  onAuthenticated: (session: { token: string; role: string; userId: string; email?: string; nickname?: string }) => Promise<void>
}) {
  const { t } = useTranslation()
  const router = useRouter()
  const ids = googleClientIds()
  const googleReady = googleSignInConfigured()
  const [appleReady, setAppleReady] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [, googleResponse, promptGoogle] = Google.useIdTokenAuthRequest({
    webClientId: ids.web || undefined,
    iosClientId: ids.ios || undefined,
    androidClientId: ids.android || undefined,
  })

  useEffect(() => {
    void appleSignInAvailable().then(setAppleReady)
  }, [])

  useEffect(() => {
    if (googleResponse?.type !== 'success') return
    const idToken = googleResponse.params.id_token
    if (idToken) void finish('GOOGLE', idToken)
    // finish closes over latest session handlers; token arrival is the trigger.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [googleResponse])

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
      {googleReady ? (
        <Button
          label={t('auth.continueWithGoogle')}
          variant="secondary"
          loading={busy}
          onPress={() => {
            void promptGoogle()
          }}
        />
      ) : null}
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
