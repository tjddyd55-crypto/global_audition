import { useQuery } from '@tanstack/react-query'
import { useRouter } from 'expo-router'
import { Pressable, StyleSheet, Text } from 'react-native'
import { applicationApi } from '../../src/api/endpoints'
import { queryKeys } from '../../src/api/queryKeys'
import { useAuth } from '../../src/auth/AuthProvider'
import { applicationResultCopy, applicationStatusLabel } from '../../src/domain/statusLabels'
import { EmptyState, ErrorState } from '../../src/ui/EmptyState'
import { Screen } from '../../src/ui/Screen'
import { StatusPill, toneForApplicationStatus } from '../../src/ui/StatusPill'
import { colors, radius } from '../../src/theme/tokens'
import { useTranslation } from 'react-i18next'

export default function MyApplicationsScreen() {
  const { t, i18n } = useTranslation()
  const router = useRouter()
  const { isAuthenticated, ready } = useAuth()
  const query = useQuery({
    queryKey: [...queryKeys.myApplications, i18n.language],
    queryFn: applicationApi.listMine,
    enabled: isAuthenticated,
  })

  if (ready && !isAuthenticated) {
    return (
      <Screen topInset={false}>
        <EmptyState title={t('myApplications.loginTitle')} body={t('myApplications.loginBody')} actionLabel={t('common.login')} onAction={() => router.push('/(auth)/login')} />
      </Screen>
    )
  }

  return (
    <Screen topInset={false} loading={query.isLoading} refreshing={query.isFetching} onRefresh={() => void query.refetch()}>
      <Text style={styles.heading}>{t('myApplications.title')}</Text>
      {query.isError ? <ErrorState message={t('myApplications.loadFailed')} onRetry={() => void query.refetch()} /> : null}
      {(query.data ?? []).map((item) => (
        <Pressable
          key={item.id}
          onPress={() => router.push(`/applications/${item.id}`)}
          style={styles.card}
          accessibilityRole="button"
          accessibilityLabel={item.auditionTitle}
        >
          <StatusPill label={applicationStatusLabel(item.status)} tone={toneForApplicationStatus(item.status)} />
          <Text style={styles.title}>{item.auditionTitle}</Text>
          <Text style={styles.meta}>{applicationResultCopy(item.status)}</Text>
          {item.auditionStatus === 'CANCELLED' ? (
            <Text style={styles.meta}>{t('myApplications.auditionCancelled', { defaultValue: 'Audition cancelled.' })}</Text>
          ) : null}
          {item.refundStatus === 'SUCCEEDED' ? (
            <Text style={styles.meta}>
              {t('myApplications.refundSummary', {
                defaultValue: 'Refunded — paid {{paid}}, free {{free}} credits, {{points}} points',
                paid: item.refundPaidCredits ?? 0,
                free: item.refundFreeCredits ?? 0,
                points: item.refundPoints ?? 0,
                date: item.refundCompletedAt ?? '',
              })}
            </Text>
          ) : null}
        </Pressable>
      ))}
      {!query.isLoading && (query.data?.length ?? 0) === 0 ? (
        <EmptyState title={t('myApplications.empty')} actionLabel={t('myApplications.browse')} onAction={() => router.push('/(tabs)/auditions')} />
      ) : null}
    </Screen>
  )
}

const styles = StyleSheet.create({
  heading: { fontSize: 22, fontWeight: '800', marginBottom: 16, color: colors.text },
  card: {
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: radius.card,
    padding: 16,
    gap: 8,
    marginBottom: 12,
  },
  title: { fontSize: 16, fontWeight: '700', color: colors.text },
  meta: { fontSize: 13, color: colors.muted, lineHeight: 20 },
})
