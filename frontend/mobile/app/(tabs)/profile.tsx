import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useRouter } from 'expo-router'
import { useEffect, useState } from 'react'
import { StyleSheet, Text, View } from 'react-native'
import { COUNTRY_CODES, timezones } from '../../../web/src/shared/utils/countries'
import { authApi, isAgencyRole, profileApi } from '../../src/api/endpoints'
import { pointsApi } from '../../src/api/points'
import { ApiError } from '../../src/api/http'
import { queryKeys } from '../../src/api/queryKeys'
import { useAuth } from '../../src/auth/AuthProvider'
import { Button } from '../../src/ui/Button'
import { Screen } from '../../src/ui/Screen'
import { TextField } from '../../src/ui/TextField'
import { SelectField } from '../../src/ui/SelectField'
import { accountRoleLabel } from '../../src/domain/statusLabels'
import { colors, radius } from '../../src/theme/tokens'
import { useTranslation } from 'react-i18next'
import { formatNum } from '../../src/i18n/format'
import { invalidatePublicChannelQueries } from '../../../web/src/shared/channel/publicChannelCache'

export default function ProfileScreen() {
  const { t } = useTranslation()
  const router = useRouter()
  const { isAuthenticated, ready, session, logout } = useAuth()
  const queryClient = useQueryClient()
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
  const [gender, setGender] = useState('')
  const [saveNote, setSaveNote] = useState<{ ok: boolean; text: string } | null>(null)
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
    setGender((query.data.gender ?? '').toUpperCase())
  }, [query.data])

  if (!ready) {
    return <Screen topInset={false} loading />
  }

  if (!isAuthenticated) {
    return (
      <Screen topInset={false}>
        <View style={styles.guestActions}>
          <Button testID="profile-login" label={t('common.login')} onPress={() => router.push('/(auth)/login')} />
          <Button label={t('common.register')} variant="secondary" onPress={() => router.push('/(auth)/register')} />
        </View>
      </Screen>
    )
  }

  return (
    <Screen topInset={false} loading={query.isLoading}>
      {points.data ? <View style={styles.langRow}>
        <Text style={styles.meta}>{t('points.credit')} {formatNum(points.data.creditBalance)} C</Text>
        <Button variant="secondary" label={t('points.balance') + ' ' + formatNum(points.data.pointBalance) + ' P'} onPress={() => router.push('/points')} />
        <Button variant="secondary" label={t('invite.title')} onPress={() => router.push('/invite')} />
      </View> : null}
      <Text style={styles.meta}>{session?.email}</Text>
      <Text style={styles.role}>{accountRoleLabel(session?.role)}</Text>

      <View style={styles.card}>
        <TextField label={t('profile.name')} value={name} onChangeText={setName} autoCapitalize="words" />
        <TextField label={t('profile.nickname')} value={nickname} onChangeText={setNickname} />
        <SelectField
          testID="profile-country-select"
          label={t('profile.residenceCountry')}
          value={countryCode}
          onChange={setCountryCode}
          placeholder={t('nationality.unspecified')}
          options={COUNTRY_CODES.map((code) => ({ value: code, label: t(`countries.${code}`) }))}
        />
        <SelectField
          testID="profile-timezone-select"
          label={t('profile.timezone')}
          value={timezone}
          onChange={setTimezone}
          placeholder={t('register.selectTimezone')}
          options={timezones.map((zone) => ({ value: zone.value, label: zone.label }))}
        />
        <TextField label={t('profile.intro')} value={intro} onChangeText={setIntro} multiline />
        <TextField label={t('studio.career')} value={career} onChangeText={setCareer} multiline />
        <TextField label={t('studio.specialties')} value={specialties} onChangeText={setSpecialties} multiline />
        <TextField label={t('studio.activity')} value={activity} onChangeText={setActivity} multiline />
        {session?.role === 'APPLICANT' ? (
          <SelectField
            testID="profile-gender-select"
            label={t('register.gender')}
            value={gender}
            onChange={setGender}
            placeholder={t('register.pickGender')}
            options={[{ value: 'MALE', label: t('register.male') }, { value: 'FEMALE', label: t('register.female') }]}
          />
        ) : null}
        {saveNote ? <Text testID="profile-save-note" style={saveNote.ok ? styles.saved : styles.saveError}>{saveNote.text}</Text> : null}
        <Button
          label={t('profile.save')}
          loading={saving}
          onPress={async () => {
            setSaving(true)
            setSaveNote(null)
            try {
              await profileApi.patch({
                ...(gender ? { gender } : {}),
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
              void invalidatePublicChannelQueries(queryClient)
              setSaveNote({ ok: true, text: t('studio.saved') })
            } catch (err) {
              setSaveNote({ ok: false, text: err instanceof ApiError && err.message ? err.message : t('studio.saveFailed') })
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
        <Button testID="profile-credits" label={t('nav.credits')} variant="secondary" onPress={() => router.push('/credits')} />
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
  meta: { color: colors.muted, marginTop: 4 },
  saved: { color: colors.purple, fontWeight: '700', marginTop: 4 },
  saveError: { color: colors.dangerText, marginTop: 4 },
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
})
