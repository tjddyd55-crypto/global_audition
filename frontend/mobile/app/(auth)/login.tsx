import { useLocalSearchParams, useRouter } from 'expo-router'
import { safeNextPath } from '../../../web/src/shared/auth/safeNext'
import { useRef, useState } from 'react'
import { Keyboard, KeyboardAvoidingView, StyleSheet, Text } from 'react-native'
import { useAuth } from '../../src/auth/AuthProvider'
import { SocialLoginButtons } from '../../src/features/auth/SocialLoginButtons'
import { AGENCY_APPLICATION_ROUTE, needsAgencyStatusScreen } from '../../src/features/agency/applicationStatus'
import { API_BASE_URL, isCurrentApiLoopback } from '../../src/config/env'
import { describeLoginFailure, iapReviewDiagnosticsEnabled, loginFailureMessageKey } from '../../src/features/auth/loginFailureDiagnostic'
import { Button } from '../../src/ui/Button'
import { Screen } from '../../src/ui/Screen'
import { TextField } from '../../src/ui/TextField'
import { colors } from '../../src/theme/tokens'
import { useTranslation } from 'react-i18next'

export default function LoginScreen() {
  const { t } = useTranslation()
  const router = useRouter()
  const { login, acceptSession } = useAuth()
  const { next } = useLocalSearchParams<{ next?: string }>()
  const nextPath = safeNextPath(typeof next === 'string' ? next : null)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const emailRef = useRef('')
  const passwordRef = useRef('')
  const [error, setError] = useState<string | null>(null)
  const [failureDiagnostic, setFailureDiagnostic] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  const commitEmail = (value: string) => {
    emailRef.current = value
    setEmail(value)
  }
  const commitPassword = (value: string) => {
    passwordRef.current = value
    setPassword(value)
  }

  const submitLogin = async () => {
    Keyboard.dismiss()
    await waitForCommittedInput()
    setError(null)
    setFailureDiagnostic(null)
    setLoading(true)
    try {
      const me = await login(emailRef.current.trim(), passwordRef.current)
      // 공유 링크 등에서 왔으면 같은 화면으로 돌아간다(자동 투표 없음).
      if (nextPath) router.replace(nextPath as never)
      else if (needsAgencyStatusScreen(me)) router.replace(AGENCY_APPLICATION_ROUTE as never)
      else router.replace('/(tabs)')
    } catch (err) {
      setError(t(loginFailureMessageKey(err)))
      if (iapReviewDiagnosticsEnabled()) setFailureDiagnostic(describeLoginFailure(err, API_BASE_URL))
    } finally {
      setLoading(false)
    }
  }

  return (
    <Screen>
      <KeyboardAvoidingView behavior="padding" style={styles.box}>
        <Text style={styles.title}>{t('auth.loginTitle')}</Text>
        {isCurrentApiLoopback() ? (
          <Text style={styles.warn}>
            {t('auth.apiLoopbackWarn')} {API_BASE_URL}
          </Text>
        ) : null}
        <TextField
          testID="login-email"
          label={t('auth.email')}
          value={email}
          onChangeText={commitEmail}
          onCommitText={commitEmail}
          keyboardType="email-address"
          autoComplete="off"
          autoCorrect={false}
          textContentType="none"
        />
        <TextField
          testID="login-password"
          label={t('auth.password')}
          value={password}
          onChangeText={commitPassword}
          onCommitText={commitPassword}
          secureTextEntry
          autoComplete="off"
          autoCorrect={false}
          textContentType="none"
        />
        {error ? <Text style={styles.error}>{error}</Text> : null}
        {failureDiagnostic ? (
          <Text testID="login-failure-diagnostic" style={styles.diagnostic}>
            {failureDiagnostic}
          </Text>
        ) : null}
        <Button
          testID="login-submit"
          label={t('auth.loginButton')}
          loading={loading}
          onPress={() => {
            void submitLogin()
          }}
        />
        <SocialLoginButtons
          onAuthenticated={async (session) => {
            const me = await acceptSession(session as never)
            if (nextPath) router.replace(nextPath as never)
            else if (needsAgencyStatusScreen(me)) router.replace(AGENCY_APPLICATION_ROUTE as never)
            else router.replace('/(tabs)')
          }}
        />
        <Button label={t('auth.registerButton')} variant="secondary" onPress={() => router.push({ pathname: '/(auth)/register', params: nextPath ? { next: nextPath } : {} })} />
        <Button label={t('auth.findAccount')} variant="secondary" onPress={() => router.push('/(auth)/recover')} />
      </KeyboardAvoidingView>
    </Screen>
  )
}

const LOGIN_COMMIT_DELAY_MS = 120

function waitForCommittedInput(): Promise<void> {
  return new Promise((resolve) => {
    setTimeout(resolve, LOGIN_COMMIT_DELAY_MS)
  })
}

const styles = StyleSheet.create({
  box: { gap: 12 },
  title: { fontSize: 24, fontWeight: '800', color: colors.text, marginBottom: 8 },
  error: { color: colors.dangerText },
  diagnostic: { color: colors.muted, fontSize: 12 },
  warn: { color: colors.warnText, backgroundColor: colors.warnBg, padding: 10, borderRadius: 8, lineHeight: 20 },
})
