import { useQuery } from '@tanstack/react-query'
import { useLocalSearchParams, useRouter } from 'expo-router'
import { StyleSheet, Text, View } from 'react-native'
import { creditApi } from '../../src/api/endpoints'
import { queryKeys } from '../../src/api/queryKeys'
import { RequireAuth } from '../../src/auth/RequireAuth'
import { Button } from '../../src/ui/Button'
import { EmptyState } from '../../src/ui/EmptyState'
import { Screen } from '../../src/ui/Screen'
import { useTranslation } from 'react-i18next'
import { formatCount, formatNum } from '../../src/i18n/format'
import { iapApi, iapChannel } from '../../src/features/payments/iapApi'
import { useNativeIap } from '../../src/features/payments/useNativeIap'
import { displayPriceForSku, storePurchaseBlocked } from '../../src/features/payments/storePrice'
import { apiRequest } from '../../src/api/http'
import { colors, radius } from '../../src/theme/tokens'

function ledgerSign(amount: number, type: string, reason: string): string {
  if (type === 'USE' || amount < 0) return `-${Math.abs(amount)}`
  return `+${Math.abs(amount)}`
}

function ledgerLabel(t: (key: string) => string, type: string, reason: string): string {
  if (reason === 'PACKAGE_PURCHASE') return t('credits.reasonPurchase')
  if (reason === 'AUDITION_APPLY') return t('credits.reasonApply')
  if (reason === 'ADMIN_GRANT' || type === 'GRANT') return t('credits.reasonGrant')
  if (reason === 'ADMIN_DEDUCT') return t('credits.reasonDeduct')
  if (reason === 'SIGNUP_REWARD') return t('credits.reasonSignup')
  if (type === 'REFUND') return t('credits.reasonRefund')
  return reason || type
}

export default function CreditStoreScreen() {
  const { t, i18n } = useTranslation()
  const router = useRouter()
  const { returnTo } = useLocalSearchParams<{ returnTo?: string }>()
  const balance = useQuery({ queryKey: queryKeys.creditBalance, queryFn: creditApi.balance })
  const points = useQuery({
    queryKey: ['points', 'dashboard'],
    queryFn: () => apiRequest<{ quote?: { pointBalance?: number } }>('/me/points'),
  })
  const channel = iapChannel()
  const catalog = useQuery({ queryKey: ['iap', 'catalog', channel], queryFn: () => iapApi.catalog(channel) })
  const storeIds = (catalog.data ?? []).map((item) => item.storeProductId)
  const iap = useNativeIap(storeIds)
  const ledger = useQuery({ queryKey: queryKeys.creditLedger, queryFn: creditApi.ledger })

  return (
    <RequireAuth message={t('credits.loginRequired')}>
      <Screen
        loading={balance.isLoading}
        onRefresh={async () => {
          await Promise.all([balance.refetch(), catalog.refetch(), points.refetch(), ledger.refetch()])
        }}
      >
        <Text style={styles.heading} testID="credits-store">{t('credits.title')}</Text>
        <View style={styles.balanceCard}>
          <Text style={styles.muted}>{t('studio.balance')}</Text>
          <Text style={styles.balance}>{formatCount(balance.data?.balance ?? 0, i18n.language)}</Text>
          <Text style={styles.muted}>
            {t('studio.freeRemaining')} {formatCount(balance.data?.freeRemaining ?? 0, i18n.language)} · {t('studio.paidRemaining')}{' '}
            {formatCount(balance.data?.paidRemaining ?? 0, i18n.language)}
          </Text>
          <Text style={styles.muted}>{t('studio.policyFreeFirst')}</Text>
          <Text style={styles.muted}>
            {t('credits.pointBalance')}: {points.isSuccess ? formatCount(points.data?.quote?.pointBalance ?? 0, i18n.language) : '—'}
          </Text>
        </View>

        <Text style={styles.section}>{t('credits.packages')}</Text>
        {catalog.isError ? (
          <EmptyState title={t('common.error')} actionLabel={t('common.retry')} onAction={() => void catalog.refetch()} />
        ) : null}
        {(catalog.data ?? []).map((item) => {
          const price = displayPriceForSku(iap.products, item.storeProductId)
          const blocked = storePurchaseBlocked({
            nativeAvailable: iap.nativeAvailable,
            ready: iap.ready,
            lookupError: iap.error,
            price,
          })
          const after = (balance.data?.balance ?? 0) + item.credits + item.bonusCredits
          return (
            <View key={item.packageId} style={styles.card}>
              <Text style={styles.pkgName}>{item.packageName}{item.featured ? ` · ${t('credits.featuredBadge')}` : ''}</Text>
              <Text style={styles.meta}>
                {formatNum(item.credits)}{item.bonusCredits > 0 ? ` +${formatNum(item.bonusCredits)}` : ''} {t('credits.creditUnit')}
              </Text>
              <Text style={styles.meta}>
                {price ? `${t('credits.chargedAmount')}: ${price}` : t('credits.storePriceBlocked')}
              </Text>
              {balance.isSuccess ? (
                <Text style={styles.meta}>{t('credits.expectedBalance')}: {formatCount(after, i18n.language)}</Text>
              ) : null}
              <Button
                testID={`credits-buy-${item.storeProductId}`}
                label={t('credits.charge')}
                disabled={blocked}
                onPress={() =>
                  router.push({
                    pathname: '/credits/checkout',
                    params: returnTo ? { packageId: item.packageId, returnTo } : { packageId: item.packageId },
                  })
                }
              />
            </View>
          )
        })}
        {catalog.data && catalog.data.length === 0 ? <Text style={styles.muted}>{t('credits.emptyPackages')}</Text> : null}
        <Text style={styles.muted}>{t('credits.supportHint')}</Text>

        <Text style={styles.section}>{t('credits.ledger')}</Text>
        {(ledger.data?.content ?? []).map((row) => (
          <View key={row.id} style={styles.ledgerRow}>
            <Text style={styles.ledgerLabel}>{ledgerLabel(t, row.type, row.reason)}</Text>
            <Text style={row.amount < 0 || row.type === 'USE' ? styles.minus : styles.plus}>
              {ledgerSign(row.amount, row.type, row.reason)}
            </Text>
          </View>
        ))}
        {ledger.data?.content.length === 0 ? <Text style={styles.muted}>{t('credits.emptyLedger')}</Text> : null}
      </Screen>
    </RequireAuth>
  )
}

const styles = StyleSheet.create({
  heading: { fontSize: 22, fontWeight: '800', color: colors.text },
  section: { marginTop: 20, marginBottom: 8, fontWeight: '700', color: colors.text },
  muted: { color: colors.muted },
  balanceCard: {
    marginTop: 12,
    padding: 16,
    borderRadius: radius.card,
    backgroundColor: colors.heroStart,
    borderWidth: 1,
    borderColor: colors.border,
  },
  balance: { fontSize: 32, fontWeight: '800', color: colors.purple, marginTop: 4 },
  card: {
    padding: 14,
    borderRadius: radius.card,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.surface,
    gap: 8,
    marginBottom: 10,
  },
  pkgName: { fontWeight: '700', color: colors.text },
  meta: { color: colors.muted },
  ledgerRow: { flexDirection: 'row', justifyContent: 'space-between', paddingVertical: 10, borderBottomWidth: 1, borderBottomColor: colors.border },
  ledgerLabel: { color: colors.text },
  plus: { color: colors.successText, fontWeight: '700' },
  minus: { color: colors.dangerText, fontWeight: '700' },
})
