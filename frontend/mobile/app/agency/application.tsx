import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRouter } from 'expo-router'
import { useEffect, useState } from 'react'
import { StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { agencyApplicationApi } from '../../src/api/endpoints'
import { ApiError } from '../../src/api/http'
import { useAuth } from '../../src/auth/AuthProvider'
import { RequireAuth } from '../../src/auth/RequireAuth'
import {
  agencyStateHintKey,
  agencyStateKey,
  documentUploadPart,
  needsRoleRefresh,
} from '../../src/features/agency/applicationStatus'
import { pickLibraryImage } from '../../src/features/media/pickMedia'
import { Button } from '../../src/ui/Button'
import { Screen } from '../../src/ui/Screen'
import { countryNameLabel } from '../../src/domain/statusLabels'
import { colors, radius, space } from '../../src/theme/tokens'

/** 기획사 가입 신청 상태. 국가 관리자(또는 본사) 결정을 보여 주고, 사업자등록증 사진을 시스템 선택기로만 받는다. */
export default function AgencyApplicationScreen() {
  const { t } = useTranslation()
  const router = useRouter()
  const queryClient = useQueryClient()
  const { isAuthenticated, session, refreshSession } = useAuth()
  const [notice, setNotice] = useState<string | null>(null)
  const key = ['me', 'agency-application', session?.userId] as const
  const application = useQuery({ queryKey: key, queryFn: agencyApplicationApi.mine, enabled: isAuthenticated })
  const state = application.data?.approvalState ?? null

  // 승인·정지 직후 세션 역할이 남아 있으면 토큰을 다시 받는다.
  useEffect(() => {
    if (state && needsRoleRefresh(session, state)) void refreshSession()
  }, [state, session, refreshSession])

  const upload = useMutation({
    mutationFn: async () => {
      const picked = await pickLibraryImage()
      if (!picked) return null
      return agencyApplicationApi.uploadDocument(documentUploadPart(picked))
    },
    onSuccess: (row) => {
      if (!row) return
      queryClient.setQueryData(key, row)
      setNotice(t('agencyApplication.documentUploaded'))
    },
    onError: (err) => setNotice(err instanceof ApiError && err.status === 409 ? t('agencyApplication.loadFailed') : t('agencyApplication.documentFailed')),
  })

  const data = application.data
  return (
    <RequireAuth message={t('apply.loginRequired')}>
      <Screen loading={application.isLoading} onRefresh={() => { void application.refetch(); void refreshSession() }}>
        <Text style={styles.title}>{t('agencyApplication.title')}</Text>
        {application.isError ? <Text style={styles.error}>{t('agencyApplication.loadFailed')}</Text> : null}
        {application.isSuccess && !data ? <Text style={styles.meta}>{t('agencyApplication.empty')}</Text> : null}
        {data ? (
          <View style={styles.card}>
            <Text style={styles.heading}>{data.displayName}</Text>
            <Text style={styles.meta}>{t('agencyApplication.country')}: {countryNameLabel(data.countryCode)}</Text>
            <Text style={styles.state} testID="agency-application-state">
              {t('agencyApplication.state')}: {t(agencyStateKey(data.approvalState))}
            </Text>
            <Text style={styles.meta}>{t(agencyStateHintKey(data.approvalState))}</Text>
            {data.supplementReason ? (
              <View style={styles.reason}>
                <Text style={styles.label}>{t('agencyApplication.supplementReason')}</Text>
                <Text style={styles.body}>{data.supplementReason}</Text>
              </View>
            ) : null}
          </View>
        ) : null}
        {data ? (
          <View style={styles.card}>
            <Text style={styles.heading}>{t('agencyApplication.documentTitle')}</Text>
            <Text style={styles.meta}>
              {data.licenseDocumentSubmitted ? t('agencyApplication.documentSubmitted') : t('agencyApplication.documentMissing')}
            </Text>
            {data.documentUploadAllowed ? (
              <>
                <Text style={styles.meta}>{t('agencyApplication.documentHint')}</Text>
                <Button
                  label={t(data.licenseDocumentSubmitted ? 'agencyApplication.documentReplace' : 'agencyApplication.documentPick')}
                  variant="secondary"
                  loading={upload.isPending}
                  onPress={() => { setNotice(null); upload.mutate() }}
                />
              </>
            ) : null}
          </View>
        ) : null}
        {notice ? <Text style={styles.meta}>{notice}</Text> : null}
        <View style={styles.actions}>
          {state === 'APPROVED' ? (
            <Button label={t('agencyApplication.openAgencyTools')} onPress={() => { void refreshSession().finally(() => router.replace('/(tabs)/profile')) }} />
          ) : null}
          <Button label={t('agencyApplication.refresh')} variant="secondary" onPress={() => { setNotice(null); void application.refetch(); void refreshSession() }} />
        </View>
      </Screen>
    </RequireAuth>
  )
}

const styles = StyleSheet.create({
  title: { fontSize: 22, fontWeight: '700', color: colors.text, marginBottom: 12 },
  card: { borderWidth: 1, borderColor: colors.border, borderRadius: radius.card, padding: 14, backgroundColor: colors.surface, gap: 8, marginBottom: 12 },
  heading: { fontSize: 17, fontWeight: '700', color: colors.text },
  state: { fontSize: 16, fontWeight: '600', color: colors.text },
  meta: { fontSize: 14, color: colors.muted, marginBottom: 6 },
  label: { fontSize: 13, fontWeight: '600', color: colors.text },
  body: { fontSize: 14, color: colors.text },
  reason: { backgroundColor: colors.warnBg, borderRadius: radius.input, padding: 10, gap: 4 },
  error: { color: colors.dangerText, marginBottom: 8 },
  /** 세로로 쌓인 버튼 사이 간격(프로필 링크 목록과 같은 space.sm). */
  actions: { gap: space.sm, marginTop: space.xs },
})
