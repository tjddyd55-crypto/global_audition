import { useQuery } from '@tanstack/react-query'
import { useRouter } from 'expo-router'
import { useEffect, useState } from 'react'
import { Pressable, StyleSheet, Text, View } from 'react-native'
import { COUNTRY_CODES, timezones } from '../../../web/src/shared/utils/countries'
import { authApi, isAgencyRole, profileApi } from '../../src/api/endpoints'
import { pointsApi } from '../../src/api/points'
import { ApiError } from '../../src/api/http'
import { queryKeys } from '../../src/api/queryKeys'
import { useAuth } from '../../src/auth/AuthProvider'
import { Button } from '../../src/ui/Button'
import { Screen } from '../../src/ui/Screen'
import { TextField } from '../../src/ui/TextField'
import { persistLocale } from '../../src/i18n/LocaleProvider'
import { PUBLIC_SELECTOR } from '../../src/i18n/runtime'
import { colors, radius } from '../../src/theme/tokens'
import { useTranslation } from 'react-i18next'

export default function ProfileScreen() {
  const { t, i18n } = useTranslation()
  const router = useRouter()
  const { isAuthenticated, ready, session, logout } = useAuth()
  const query = useQuery({ queryKey: queryKeys.profile, queryFn: profileApi.get, enabled: isAuthenticated })
  const points = useQuery({queryKey:['points','quote',session?.userId],queryFn:pointsApi.quote,enabled:isAuthenticated,retry:false})
  const [name, setName] = useState('')
  const [nickname, setNickname] = useState('')
  const [countryCode, setCountryCode] = useState('')
  const [timezone, setTimezone] = useState('')
  const [intro, setIntro] = useState('')
  const [career, setCareer] = useState('')
  const [activity, setActivity] = useState('')
  const [specialties, setSpecialties] = useState('')
  const [saving, setSaving] = useState(false)
  const [recoveryNote, setRecoveryNote] = useState<string | null>(null)
  const [issuedCode, setIssuedCode] = useState<string | null>(null)

  useEffect(() => {
    if (!query.data) return
    setName(query.data.name ?? '')
    setNickname(query.data.nickname ?? '')
    setCountryCode((query.data.countryCode ?? '').trim().toUpperCase())
    setTimezone((query.data.timezone ?? '').trim())
    setIntro(query.data.introText ?? '')
    setCareer(query.data.careerText ?? '')
    setActivity((query.data.activityFields ?? []).join('\n'))
    setSpecialties((query.data.categories ?? []).join('\n'))
  }, [query.data])

  if (ready && !isAuthenticated) {
    return (
      <Screen topInset={false}>
        <View style={styles.guestActions}>
          <Text style={styles.heading}>{t('profile.title')}</Text>
          <Button label={t('common.login')} onPress={() => router.push('/(auth)/login')} />
          <Button label={t('common.register')} variant="secondary" onPress={() => router.push('/(auth)/register')} />
        </View>
      </Screen>
    )
  }

  return (
    <Screen topInset={false} loading={query.isLoading}>
      <Text style={styles.heading}>{t('profile.title')}</Text>
      {points.data ? <View style={styles.langRow}>
        <Text style={styles.meta}>{t('points.credit')} {points.data.creditBalance} C</Text>
        <Button variant="secondary" label={t('points.balance') + ' ' + points.data.pointBalance + ' P'} onPress={() => router.push('/points')} />
      </View> : null}
      <View style={styles.langRow}>
        <Text style={styles.meta}>{t('profile.language')}</Text>
        <View style={styles.langBtns}>
          {PUBLIC_SELECTOR.map((code) => (
            <Button
              key={code}
              label={t(`locale.${code}`)}
              variant={i18n.language === code ? 'primary' : 'secondary'}
              onPress={() => void persistLocale(code)}
            />
          ))}
        </View>
      </View>
      <Text style={styles.meta}>{session?.email}</Text>
      <Text style={styles.role}>{session?.role}</Text>

      <View style={styles.card}>
        <TextField label={t('profile.name')} value={name} onChangeText={setName} autoCapitalize="words" />
        <TextField label={t('profile.nickname')} value={nickname} onChangeText={setNickname} />
        <Text style={styles.meta}>{t('profile.residenceCountry')}</Text>
        <View style={styles.langBtns}>
          <Pressable onPress={() => setCountryCode('')} accessibilityRole="button">
            <Text style={countryCode === '' ? styles.picked : styles.meta}>{t('nationality.unspecified')}</Text>
          </Pressable>
          {COUNTRY_CODES.map((code) => (
            <Pressable key={code} onPress={() => setCountryCode(code)} accessibilityRole="button">
              <Text style={countryCode === code ? styles.picked : styles.meta}>{t(`countries.${code}`)}</Text>
            </Pressable>
          ))}
        </View>
        <Text style={styles.meta}>{t('profile.timezone')}</Text>
        <View style={styles.langBtns}>
          <Pressable onPress={() => setTimezone('')} accessibilityRole="button">
            <Text style={timezone === '' ? styles.picked : styles.meta}>{t('register.selectTimezone')}</Text>
          </Pressable>
          {timezones.map((zone) => (
            <Pressable key={zone.value} onPress={() => setTimezone(zone.value)} accessibilityRole="button">
              <Text style={timezone === zone.value ? styles.picked : styles.meta}>{zone.label}</Text>
            </Pressable>
          ))}
        </View>
        <TextField label={t('profile.intro')} value={intro} onChangeText={setIntro} multiline />
        <TextField label={t('studio.career')} value={career} onChangeText={setCareer} multiline />
        <TextField label={t('studio.specialties')} value={specialties} onChangeText={setSpecialties} multiline />
        <TextField label={t('studio.activity')} value={activity} onChangeText={setActivity} multiline />
        <Button
          label={t('profile.save')}
          loading={saving}
          onPress={async () => {
            setSaving(true)
            try {
              await profileApi.patch({
                name,
                nickname,
                countryCode,
                timezone,
                introText: intro,
                careerText: career,
                categories: specialties
                  .split('\n')
                  .map((line) => line.trim())
                  .filter((line) => line.length > 0)
                  .slice(0, 3),
                activityFields: activity
                  .split('\n')
                  .map((line) => line.trim())
                  .filter((line) => line.length > 0),
              })
              await query.refetch()
            } finally {
              setSaving(false)
            }
          }}
        />
      </View>

      {issuedCode ? (
        <Text selectable style={styles.meta}>
          {t('profile.recoveryOnce', { code: issuedCode })}
        </Text>
      ) : null}
      {recoveryNote ? <Text style={styles.meta}>{recoveryNote}</Text> : null}

      <View style={styles.links}>
        <Button
          label={t('profile.issueRecovery')}
          variant="secondary"
          onPress={async () => {
            try {
              const res = await authApi.issueRecoveryCodeIfMissing()
              setIssuedCode(res.recoveryCode)
              setRecoveryNote(t('profile.recoveryKeep'))
            } catch (err) {
              setRecoveryNote(err instanceof ApiError ? err.message : t('profile.issueFailed'))
            }
          }}
        />
        <Button label={t('profile.findAccount')} variant="secondary" onPress={() => router.push('/(auth)/recover')} />
        <Button label={t('nav.applications')} variant="secondary" onPress={() => router.push('/(tabs)/applications')} />
        <Button label={t('savedAuditions.menu')} variant="secondary" onPress={() => router.push('/saved')} />
        <Button label={t('studio.channel')} variant="secondary" onPress={() => router.push('/studio/channel')} />
        {!isAgencyRole(session?.role) ? (
          <Button label={t('privacy.menu')} variant="secondary" onPress={() => router.push('/privacy')} />
        ) : null}
        {session?.agencyApplicationState ? (
          <Button label={t('agencyApplication.profileEntry')} variant="secondary" onPress={() => router.push('/agency/application')} />
        ) : null}
        <Button label={t('nav.credits')} variant="secondary" onPress={() => router.push('/credits')} />
        <Button label={t('profile.notifications')} variant="secondary" onPress={() => router.push('/notifications')} />
        {!isAgencyRole(session?.role) ? (
          <Button label={t('studio.castingOffers')} variant="secondary" onPress={() => router.push('/casting')} />
        ) : null}
        {isAgencyRole(session?.role) ? (
          <Button label={t('profile.manageApplicants')} variant="secondary" onPress={() => router.push('/agency/applicants')} />
        ) : null}
        {isAgencyRole(session?.role) ? (
          <Button
            label={t('agency.navTalents')}
            variant="secondary"
            onPress={() => router.push({ pathname: '/web', params: { path: '/ko/my/talents' } })}
          />
        ) : null}
        {isAgencyRole(session?.role) ? (
          <Button
            label={t('agency.navCasting')}
            variant="secondary"
            onPress={() => router.push({ pathname: '/web', params: { path: '/ko/my/casting' } })}
          />
        ) : null}
        <Button
          label={t('profile.createAuditionWeb')}
          variant="secondary"
          onPress={() => router.push({ pathname: '/web', params: { path: '/ko/my/auditions' } })}
        />
        <Button label={t('accountDeletion.title')} variant="secondary" onPress={() => router.push('/account-deletion')} />
        <Button label={t('common.logout')} variant="danger" onPress={() => void logout()} />
      </View>
    </Screen>
  )
}

const styles = StyleSheet.create({
  guestActions: { gap: 8 },
  heading: { fontSize: 22, fontWeight: '800', color: colors.text },
  meta: { color: colors.muted, marginTop: 4 },
  picked: { color: colors.purple, fontWeight: '700', marginTop: 4 },
  role: { color: colors.purple, fontWeight: '700', marginBottom: 16, marginTop: 4 },
  card: {
    backgroundColor: colors.surface,
    borderRadius: radius.card,
    borderWidth: 1,
    borderColor: colors.border,
    padding: 16,
    gap: 12,
  },
  links: { marginTop: 20, gap: 10 },
  langRow: { marginBottom: 16, gap: 8 },
  langBtns: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
})
