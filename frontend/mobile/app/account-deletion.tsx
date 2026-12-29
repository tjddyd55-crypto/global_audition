import { useQuery } from '@tanstack/react-query'
import { Button, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native'
import { useRouter } from 'expo-router'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { accountDeletionApi } from '../src/api/endpoints'
import { useAuth } from '../src/auth/AuthProvider'
import { ApiError } from '../src/api/http'
import { formatNum } from '../src/i18n/format'
import { FacebookDeletionReauth, GoogleDeletionReauth } from '../src/features/auth/SocialLoginButtons'
import { SocialBrandButton } from '../src/features/auth/SocialBrandButton'
import {
  appleSignInAvailable,
  facebookSignInConfigured,
  googleSignInConfigured,
  requestAppleIdentity,
} from '../src/features/auth/socialAuth'

const CONFIRM = 'DELETE'

export default function AccountDeletionScreen() {
  const { t } = useTranslation('accountDeletion')
  const router = useRouter()
  const { logout } = useAuth()
  const eligibility = useQuery({ queryKey: ['account-deletion', 'eligibility'], queryFn: accountDeletionApi.eligibility })
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [forfeit, setForfeit] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [socialProvider, setSocialProvider] = useState<'GOOGLE' | 'APPLE' | 'FACEBOOK' | ''>('')
  const [socialIdToken, setSocialIdToken] = useState('')
  const [socialNonce, setSocialNonce] = useState<string | undefined>()
  const [appleReady, setAppleReady] = useState(false)
  const balance = Number((eligibility.data as { creditBalance?: number } | undefined)?.creditBalance ?? 0)
  const needsForfeit = Boolean((eligibility.data as { creditForfeitRequired?: boolean } | undefined)?.creditForfeitRequired)
  const passwordRequired = (eligibility.data as { passwordRequired?: boolean } | undefined)?.passwordRequired !== false

  useEffect(() => {
    void appleSignInAvailable().then(setAppleReady)
  }, [])

  return (
    <ScrollView contentContainerStyle={styles.wrap}>
      <Text style={styles.title}>{t('title')}</Text>
      <Text style={styles.body}>{t('intro')}</Text>
      {needsForfeit ? (
        <Text style={styles.body} onPress={() => setForfeit((value) => !value)}>
          {forfeit ? '☑' : '☐'} {t('forfeitCredits', { balance: formatNum(balance) })}
        </Text>
      ) : null}
      {passwordRequired ? (
        <TextInput secureTextEntry value={password} onChangeText={setPassword} placeholder={t('password')} style={styles.input} />
      ) : (
        <View style={styles.gap}>
          <Text style={styles.body}>{t('socialReauthHint')}</Text>
          {googleSignInConfigured() ? (
            <GoogleDeletionReauth
              onToken={(idToken) => {
                setSocialProvider('GOOGLE')
                setSocialIdToken(idToken)
              }}
            />
          ) : null}
          {appleReady ? (
            <SocialBrandButton
              provider="APPLE"
              label={t('socialReauthApple')}
              onPress={() => {
                void requestAppleIdentity().then((apple) => {
                  setSocialProvider('APPLE')
                  setSocialIdToken(apple.idToken)
                  setSocialNonce(apple.nonce)
                }).catch(() => setError(t('failed')))
              }}
            />
          ) : null}
          {facebookSignInConfigured() ? (
            <FacebookDeletionReauth
              onToken={(idToken) => {
                setSocialProvider('FACEBOOK')
                setSocialIdToken(idToken)
              }}
            />
          ) : null}
          {socialIdToken ? <Text style={styles.body}>{t('socialReauthDone')}</Text> : null}
        </View>
      )}
      <TextInput value={confirm} onChangeText={setConfirm} placeholder={t('confirmPhrase', { phrase: CONFIRM })} style={styles.input} autoCapitalize="characters" />
      <Button
        title={t('submit')}
        color="#b91c1c"
        onPress={async () => {
          setError(null)
          try {
            await accountDeletionApi.delete({
              currentPassword: password,
              agreeCreditForfeit: needsForfeit ? forfeit || balance === 0 : true,
              confirmPhrase: confirm,
              socialProvider: socialProvider || undefined,
              socialIdToken: socialIdToken || undefined,
              socialNonce,
            })
            await logout()
            router.replace('/(auth)/login')
          } catch (e) {
            setError(e instanceof ApiError ? e.message : t('failed'))
          }
        }}
      />
      {error ? <Text style={styles.error}>{error}</Text> : null}
      <View style={styles.gap} />
      <Button title={t('publicTitle')} onPress={() => router.push({ pathname: '/web', params: { path: '/ko/account-deletion' } })} />
    </ScrollView>
  )
}

const styles = StyleSheet.create({
  wrap: { padding: 16, gap: 12 },
  title: { fontSize: 20, fontWeight: '700' },
  body: { fontSize: 14, lineHeight: 20 },
  input: { borderWidth: 1, borderColor: '#ddd', borderRadius: 8, padding: 10 },
  error: { color: '#b91c1c' },
  gap: { height: 8 },
})
