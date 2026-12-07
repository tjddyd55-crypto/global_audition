import { useQuery } from '@tanstack/react-query'
import { Button, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native'
import { useRouter } from 'expo-router'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { accountDeletionApi } from '../src/api/endpoints'
import { useAuth } from '../src/auth/AuthProvider'
import { ApiError } from '../src/api/http'
import { formatNum } from '../src/i18n/format'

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
  const balance = Number((eligibility.data as { creditBalance?: number } | undefined)?.creditBalance ?? 0)
  const needsForfeit = Boolean((eligibility.data as { creditForfeitRequired?: boolean } | undefined)?.creditForfeitRequired)

  return (
    <ScrollView contentContainerStyle={styles.wrap}>
      <Text style={styles.title}>{t('title')}</Text>
      <Text style={styles.body}>{t('intro')}</Text>
      {needsForfeit ? (
        <Text style={styles.body}>{t('forfeitCredits', { balance: formatNum(balance) })}</Text>
      ) : null}
      <TextInput secureTextEntry value={password} onChangeText={setPassword} placeholder={t('password')} style={styles.input} />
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