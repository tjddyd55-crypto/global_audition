import { BilibiliPreview } from '../../../src/features/media/BilibiliPreview'
import { VideoLinkPreview } from '../../../src/features/media/VideoLinkPreview'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocalSearchParams, useRouter } from 'expo-router'
import { useEffect, useMemo, useState } from 'react'
import { KeyboardAvoidingView, StyleSheet, Text, View } from 'react-native'
import { applicationApi, creditApi, profileApi } from '../../../src/api/endpoints'
import { pointsApi } from '../../../src/api/points'
import type { PointPayment } from '../../../../web/src/shared/audition/points'
import { queryKeys } from '../../../src/api/queryKeys'
import { RequireAuth } from '../../../src/auth/RequireAuth'
import { useAuth } from '../../../src/auth/AuthProvider'
import { ApiError } from '../../../src/api/http'
import { mapApiError } from '../../../src/api/errorMessage'
import { parseInsufficientCredits } from '../../../src/api/parsers'
import { calculateAge } from '../../../src/domain/age'
import { ALLOWED_NATIONALITIES, ALLOWED_SNS_PLATFORMS, nationalityLabel, snsPlatformLabel } from '../../../src/domain/statusLabels'
import { videoUrlHint, isValidAuditionVideoUrl } from '../../../src/domain/videoUrl'
import { pickLibraryVideo } from '../../../src/features/media/pickMedia'
import { Button } from '../../../src/ui/Button'
import { ConfirmDialog } from '../../../src/ui/ConfirmDialog'
import { Screen } from '../../../src/ui/Screen'
import { StickyCta } from '../../../src/ui/StickyCta'
import { TextField } from '../../../src/ui/TextField'
import { colors, radius } from '../../../src/theme/tokens'
import { useTranslation } from 'react-i18next'
import { AGE_NOT_ELIGIBLE, eligibilityRangeText, isIneligible, useApplyEligibility } from '../../../src/features/apply/applyEligibility'
import { formatNum } from '../../../src/i18n/format'
import { WithdrawalPolicyNotice, useWithdrawalPolicy } from '../../../src/features/apply/WithdrawalPolicyNotice'
import { withdrawalPolicyNotice } from '../../../src/features/apply/withdrawCopy'

export default function ApplyScreen() {
  const { t } = useTranslation()
  const { id } = useLocalSearchParams<{ id: string }>()
  const withdrawalPolicy = useWithdrawalPolicy(id)
  const router = useRouter()
  const { isAuthenticated, session } = useAuth()
  const cache = useQueryClient()
  const points = useQuery({queryKey:['points','quote',session?.userId],queryFn:pointsApi.quote,enabled:isAuthenticated,retry:false})
  const [method,selectMethod] = useState<PointPayment | null>(null)
  const profileQuery = useQuery({ queryKey: queryKeys.profile, queryFn: profileApi.get, enabled: isAuthenticated })
  const runtimeQuery = useQuery({ queryKey: queryKeys.creditRuntime, queryFn: creditApi.runtime })
  const balanceQuery = useQuery({
    queryKey: queryKeys.creditBalance,
    queryFn: creditApi.balance,
    enabled: isAuthenticated,
  })

  const [name, setName] = useState('')
  const [birthDate, setBirthDate] = useState('')
  const [nationality, setNationality] = useState('')
  const [videoUrl, setVideoUrl] = useState('')
  const [introText, setIntroText] = useState('')
  const [snsPlatform, setSnsPlatform] = useState('instagram')
  const [snsUrl, setSnsUrl] = useState('')
  const [localVideoName, setLocalVideoName] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [filled, setFilled] = useState(false)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const eligibility = useApplyEligibility(id ? String(id) : undefined, isAuthenticated)

  useEffect(() => {
    if (!profileQuery.data || filled) return
    setName(profileQuery.data.name ?? profileQuery.data.nickname ?? '')
    setBirthDate(profileQuery.data.birthDate ?? '')
    setNationality(profileQuery.data.nationality ?? '')
    setIntroText(profileQuery.data.introText ?? '')
    const first = profileQuery.data.snsLinks?.find((item) => item.platform && item.url)
    if (first) {
      setSnsPlatform(first.platform)
      setSnsUrl(first.url)
    }
    setFilled(true)
  }, [profileQuery.data, filled])

  const age = useMemo(() => (birthDate ? calculateAge(birthDate) : null), [birthDate])
  const runtime = runtimeQuery.data
  const usd = runtime?.applicationFeeUsd ?? runtime?.applicationFeeCredits ?? 0
  const credits = runtime?.applicationFeeCredits ?? runtime?.applicationFeeUsd ?? 0
  const creditMode = runtime?.applicationPaymentMode === 'CREDIT' && credits > 0
  const balance = balanceQuery.data?.balance ?? 0
  const quote = points.data
  const choosing = !!quote && (quote.pointAllowed || method !== null)
  const pointShortfall = quote ? Math.max(0, quote.pointCost-quote.pointBalance) : 0
  const insufficient = creditMode && balance < credits && method !== 'POINT'
  // 프로필 생년월일 기준으로 자격 밖이면 지원 정보를 입력하기 전에 막는다(지원서에서 생년월일을 바꾸면 서버가 다시 판단).
  const ageBlocked = isIneligible(eligibility.data) && birthDate.trim() === (profileQuery.data?.birthDate ?? '').trim()
  const cannotSubmit = ageBlocked || points.isLoading || choosing && (method===null || method==='POINT' && (!quote.pointAllowed || pointShortfall>0))

  // 가입 축하 포인트 등 포인트로 한 번 지원할 수 있으면 포인트를 먼저 고른다(크레딧으로 바꿀 수 있음).
  useEffect(() => {
    if (method === null && quote?.pointAllowed && quote.pointBalance >= quote.pointCost) selectMethod('POINT')
  }, [method, quote])

  const submit = async () => {
    setError(null)
    if (method==='POINT' && (!quote || !quote.pointAllowed || pointShortfall>0)) {
      setError(t('points.priceChanged'))
      return
    }
    if (!isValidAuditionVideoUrl(videoUrl)) {
      setError(videoUrlHint())
      return
    }
    setLoading(true)
    try {
      await applicationApi.submit({
        auditionId: id,
        ...(method === 'POINT' ? { paymentMethod: method, expectedPointCost: quote?.pointCost } : {}),
        name: name.trim() || null,
        birthDate: birthDate.trim() || null,
        age: birthDate.trim() ? age : null,
        nationality: nationality || null,
        videoUrl: videoUrl.trim(),
        introText: introText.trim() || null,
        snsLinks: snsUrl.trim() ? [{ platform: snsPlatform, url: snsUrl.trim() }] : [],
      })
      void cache.invalidateQueries({queryKey:['points']})
      void cache.invalidateQueries({queryKey:queryKeys.creditBalance})
      router.replace('/(tabs)/applications')
    } catch (err) {
      if (err instanceof ApiError) {
        const short = parseInsufficientCredits(err.body)
        if (short) {
          setError(
            t('apply.insufficientDetail', {
              usd,
              required: short.requiredCredits,
              current: short.currentCredits,
              shortfall: short.shortfallCredits,
            }),
          )
        } else if (err.status === 403 && JSON.stringify(err.body ?? '').includes(AGE_NOT_ELIGIBLE)) {
          setError(t('apply.ageIneligible', { range: eligibilityRangeText(eligibility.data, t) }))
        } else if (err.status === 403) {
          setError(t('uploader.forbidden'))
        } else if (err.status === 409 && method === 'POINT') {
          setError(t('points.priceChanged'))
          void points.refetch()
        } else if (err.status === 409) {
          setError(t('apply.alreadyDone'))
        } else {
          setError(mapApiError(err.body, t('apply.failed')))
        }
      } else {
        setError(t('apply.failed'))
      }
    } finally {
      setLoading(false)
      setConfirmOpen(false)
    }
  }

  return (
    <RequireAuth message={t('apply.loginRequired')}>
    <Screen
      footer={
        <StickyCta>
          <Button
            label={t('apply.submit')}
            loading={loading}
            disabled={cannotSubmit}
            onPress={() => {
              setError(null)
              if (!isValidAuditionVideoUrl(videoUrl)) {
                setError(videoUrlHint())
                return
              }
              if (insufficient) {
                setError(t('apply.insufficientDetail', { usd, required: formatNum(credits), current: formatNum(balance), shortfall: formatNum(credits - balance) }))
                return
              }
              if (creditMode || method === 'POINT') {
                setConfirmOpen(true)
                return
              }
              void submit()
            }}
          />
        </StickyCta>
      }
    >
      <ConfirmDialog
        visible={confirmOpen}
        message={[method==='POINT' ? t('points.pointConfirm',{n:formatNum(quote?.pointCost ?? 0)}) : t('apply.creditConfirm', { usd, credits: formatNum(credits), balance: formatNum(balance) }), withdrawalPolicyNotice(withdrawalPolicy.data, t as never)].filter(Boolean).join('\n\n')}
        confirmLabel={t('apply.title')}
        loading={loading}
        onCancel={() => setConfirmOpen(false)}
        onConfirm={() => void submit()}
      />
      <KeyboardAvoidingView behavior="padding" style={styles.form}>
        {ageBlocked ? (
          <View style={styles.warn} testID="apply-age-ineligible">
            <Text style={styles.warnText}>{t('apply.ageIneligible', { range: eligibilityRangeText(eligibility.data, t) })}</Text>
          </View>
        ) : null}
        <Text style={styles.lead}>{t('apply.urlOnlyHint')}</Text>
        <WithdrawalPolicyNotice auditionId={id} />
        {choosing && quote ? <View style={styles.warn}>
          <Text style={styles.label}>{t('points.choose')}</Text>
          <Text style={styles.meta}>{t('points.credit')} {formatNum(quote.creditBalance)} C · {t('points.balance')} {formatNum(quote.pointBalance)} P</Text>
          <Button label={t('points.creditMethod',{n:formatNum(quote.creditCost)})} variant={method==='CREDIT'?'primary':'secondary'} onPress={()=>selectMethod('CREDIT')} />
          <Button label={t('points.pointMethod',{n:formatNum(quote.pointCost)})} variant={method==='POINT'?'primary':'secondary'} disabled={!quote.pointAllowed} onPress={()=>selectMethod('POINT')} />
          {pointShortfall>0 ? <Text style={styles.warnText}>{t('points.shortfall',{n:pointShortfall})}</Text> : null}
        </View> : null}
        {!choosing && runtime && !creditMode ? <Text style={styles.meta}>{t('apply.freeApply')}</Text> : null}
        {!choosing && creditMode && !insufficient ? (
          <Text style={styles.meta}>{t('apply.creditMeta', { usd, credits, balance })}</Text>
        ) : null}
        {insufficient && (!choosing || method==='CREDIT') ? (
          <View style={styles.warn}>
            <Text style={styles.warnText}>
              {t('apply.insufficientDetail', { usd, required: formatNum(credits), current: formatNum(balance), shortfall: formatNum(credits - balance) })}
            </Text>
            <Button
              label={t('apply.charge')}
              onPress={() =>
                router.push({
                  pathname: '/credits',
                  params: { returnTo: encodeURIComponent(`/auditions/${id}/apply`) },
                })
              }
            />
          </View>
        ) : null}
        <TextField label={t('apply.name')} value={name} onChangeText={setName} autoCapitalize="words" />
        <TextField label={t('apply.birthDateHint')} value={birthDate} onChangeText={setBirthDate} placeholder="1999-01-31" />
        {age != null ? <Text style={styles.meta}>{t('apply.ageYears', { age })}</Text> : null}
        <Text style={styles.label}>{t('apply.nationality')}</Text>
        <View style={styles.chips}>
          {ALLOWED_NATIONALITIES.map((code) => (
            <Chip key={code} label={nationalityLabel(code)} selected={nationality === code} onPress={() => setNationality(code)} />
          ))}
        </View>
        <TextField label={t('apply.videoUrl')} value={videoUrl} onChangeText={setVideoUrl} keyboardType="url" placeholder="https://youtu.be/..." />
        <Text>{videoUrlHint()}</Text>
        <BilibiliPreview value={videoUrl} />
        <VideoLinkPreview value={videoUrl} />
        <Button
          label={t('apply.pickLocal')}
          variant="secondary"
          onPress={async () => {
            const picked = await pickLibraryVideo()
            if (!picked) return
            setLocalVideoName(picked.fileName ?? t('apply.localDefaultName'))
            setError(t('apply.localUnsupported'))
          }}
        />
        {localVideoName ? <Text style={styles.meta}>{t('apply.localPicked', { name: localVideoName })}</Text> : null}
        <TextField label={t('apply.intro')} value={introText} onChangeText={setIntroText} multiline />
        <Text style={styles.label}>{t('apply.snsOptional')}</Text>
        <View style={styles.chips}>
          {ALLOWED_SNS_PLATFORMS.map((platform) => (
            <Chip key={platform} label={snsPlatformLabel(platform)} selected={snsPlatform === platform} onPress={() => setSnsPlatform(platform)} />
          ))}
        </View>
        <TextField label={t('apply.snsUrl')} value={snsUrl} onChangeText={setSnsUrl} keyboardType="url" />
        {error ? <Text style={styles.error}>{error}</Text> : null}
      </KeyboardAvoidingView>
    </Screen>
    </RequireAuth>
  )
}

function Chip({ label, selected, onPress }: { label: string; selected: boolean; onPress: () => void }) {
  return (
    <Text onPress={onPress} style={[styles.chip, selected && styles.chipOn]} accessibilityRole="button">
      {label}
    </Text>
  )
}

const styles = StyleSheet.create({
  form: { gap: 12, paddingBottom: 16 },
  lead: { color: colors.muted, lineHeight: 20, fontSize: 13 },
  meta: { color: colors.muted, fontSize: 13 },
  label: { fontWeight: '700', color: colors.text },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: {
    minHeight: 36,
    paddingHorizontal: 10,
    paddingVertical: 8,
    borderRadius: radius.pill,
    borderWidth: 1,
    borderColor: colors.inputBorder,
    overflow: 'hidden',
    color: colors.muted,
  },
  chipOn: { borderColor: colors.purple, backgroundColor: colors.heroStart, color: colors.purple, fontWeight: '700' },
  error: { color: colors.dangerText, lineHeight: 20 },
  warn: { gap: 8, padding: 12, borderRadius: radius.card, backgroundColor: colors.warnBg },
  warnText: { color: colors.warnText, lineHeight: 20 },
})
