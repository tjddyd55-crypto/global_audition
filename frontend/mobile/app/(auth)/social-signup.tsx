import { useRouter } from 'expo-router'
import { useState } from 'react'
import { Pressable, StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../../src/auth/AuthProvider'
import { deviceTimezone } from '../../src/domain/deviceTimezone'
import { SignupBirthDateField } from '../../src/features/auth/SignupBirthDateField'
import { SignupCountrySelect } from '../../src/features/auth/SignupCountrySelect'
import {
  clearSocialSignupDraft,
  readSocialSignupDraft,
  socialSignup,
} from '../../src/features/auth/socialAuth'
import { socialSignupPhase } from '../../src/features/auth/socialSignupPhase'
import { readRememberedInviteCode } from '../../src/auth/inviteMemory'
import {
  EMPTY_SIGNUP_CONSENTS,
  signupConsentBody,
  signupConsentMissing,
  birthDateProblem,
  applicantSignupGenderValid,
  APPLICANT_SIGNUP_GENDERS,
  type SignupConsentState,
} from '../../../web/src/shared/privacy/model'
import { Button } from '../../src/ui/Button'
import { RecoveryCodeNotice } from '../../src/ui/RecoveryCodeNotice'
import { Screen } from '../../src/ui/Screen'
import { TextField } from '../../src/ui/TextField'
import { colors } from '../../src/theme/tokens'

export default function SocialSignupScreen() {
  const { t } = useTranslation()
  const router = useRouter()
  const { acceptSession } = useAuth()
  const [draft] = useState(() => readSocialSignupDraft())
  const [role, setRole] = useState<'APPLICANT' | 'AGENCY'>('APPLICANT')
  const [countryCode, setCountryCode] = useState('')
  const [companyName, setCompanyName] = useState('')
  const [legalName, setLegalName] = useState('')
  const [birthDate, setBirthDate] = useState('')
  const [gender, setGender] = useState('')
  const [consents, setConsents] = useState<SignupConsentState>(EMPTY_SIGNUP_CONSENTS)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [issuedCode, setIssuedCode] = useState<string | null>(null)

  const phase = socialSignupPhase(issuedCode, draft)

  if (phase === 'recovery' && issuedCode) {
    return (
      <Screen>
        <RecoveryCodeNotice recoveryCode={issuedCode} onAcknowledged={() => router.replace('/(tabs)')} />
      </Screen>
    )
  }

  if (phase === 'expired' || !draft) {
    return (
      <Screen>
        <Text style={styles.title}>{t('auth.socialSignupTitle')}</Text>
        <Text>{t('auth.socialSignupExpired')}</Text>
        <Button label={t('auth.loginTitle')} onPress={() => router.replace('/(auth)/login')} />
      </Screen>
    )
  }

  return (
    <Screen>
      <Text style={styles.title}>{t('auth.socialSignupTitle')}</Text>
      <Text style={styles.hint}>{t('auth.socialSignupHint')}</Text>
      <Text>{draft.email}</Text>
      {draft.privateRelay ? <Text style={styles.hint}>{t('auth.socialPrivateRelayHint')}</Text> : null}
      <View style={styles.row}>
        <Button label={t('auth.applicant')} variant={role === 'APPLICANT' ? 'primary' : 'secondary'} onPress={() => setRole('APPLICANT')} />
        <Button label={t('auth.business')} variant={role === 'AGENCY' ? 'primary' : 'secondary'} onPress={() => setRole('AGENCY')} />
      </View>
      <SignupCountrySelect
        label={role === 'AGENCY' ? t('auth.agencyCountry') : t('register.country')}
        value={countryCode}
        onChange={setCountryCode}
      />
      {role === 'AGENCY' ? (
        <>
          <TextField label={t('register.companyName')} value={companyName} onChangeText={setCompanyName} />
          <TextField label={t('register.legalName')} value={legalName} onChangeText={setLegalName} />
        </>
      ) : (
        <>
          <SignupBirthDateField value={birthDate} onChange={setBirthDate} />
          <View style={styles.row}>
            {APPLICANT_SIGNUP_GENDERS.map((option) => (
              <Button
                key={option}
                label={t(option === 'MALE' ? 'register.male' : 'register.female')}
                variant={gender === option ? 'primary' : 'secondary'}
                onPress={() => setGender(option)}
              />
            ))}
          </View>
        </>
      )}
      <ConsentToggles applicant={role === 'APPLICANT'} value={consents} onChange={setConsents} />
      {error ? <Text style={styles.error}>{error}</Text> : null}
      <Button
        label={t('auth.completeSocialSignup')}
        loading={loading}
        onPress={async () => {
          if (role === 'APPLICANT') {
            const birth = birthDateProblem(birthDate)
            if (birth) {
              setError(t(birth === 'required' ? 'consent.birthDateRequired' : 'consent.birthDateInvalid'))
              return
            }
            if (!applicantSignupGenderValid(gender)) {
              setError(t('consent.genderRequired'))
              return
            }
          }
          const consentState = role === 'AGENCY' ? { ...consents, privacyDisclosure: false } : consents
          if (signupConsentMissing(consentState, role === 'APPLICANT')) {
            setError(t('consent.required'))
            return
          }
          setLoading(true)
          setError(null)
          try {
            const response = await socialSignup(draft.signupTicket, {
              email: draft.email,
              password: 'social-signup',
              role,
              name: draft.name ?? undefined,
              countryCode,
              timezone: deviceTimezone(),
              companyName: role === 'AGENCY' ? companyName : undefined,
              legalName: role === 'AGENCY' ? legalName : undefined,
              birthDate,
              gender,
              ...signupConsentBody(consentState),
              inviteCode: role === 'APPLICANT' ? readRememberedInviteCode() : undefined,
            })
            await acceptSession(response)
            clearSocialSignupDraft()
            if (response.recoveryCode) setIssuedCode(response.recoveryCode)
            else router.replace('/(tabs)')
          } catch {
            setError(t('auth.registerError'))
          } finally {
            setLoading(false)
          }
        }}
      />
    </Screen>
  )
}

function ConsentToggles({
  applicant,
  value,
  onChange,
}: {
  applicant: boolean
  value: SignupConsentState
  onChange: (next: SignupConsentState) => void
}) {
  const { t } = useTranslation()
  const keys = applicant
    ? (['terms', 'privacyCollection', 'privacyDisclosure', 'marketing'] as const)
    : (['terms', 'privacyCollection', 'marketing'] as const)
  return (
    <View style={{ gap: 8, marginVertical: 8 }}>
      {keys.map((key) => (
        <Pressable key={key} onPress={() => onChange({ ...value, [key]: !value[key] })}>
          <Text>{value[key] ? '☑' : '☐'} {t(`consent.${key}`)}</Text>
        </Pressable>
      ))}
    </View>
  )
}

const styles = StyleSheet.create({
  title: { fontSize: 24, fontWeight: '800', color: colors.text, marginBottom: 8 },
  hint: { color: colors.muted, marginBottom: 8 },
  error: { color: colors.dangerText },
  row: { flexDirection: 'row', gap: 8, marginVertical: 8 },
})
