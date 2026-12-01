import { useLocalSearchParams, useRouter } from 'expo-router'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import { ActivityIndicator, Platform, StyleSheet, Text, View } from 'react-native'
import { RequireAuth } from '../../src/auth/RequireAuth'
import { Screen } from '../../src/ui/Screen'
import { Button } from '../../src/ui/Button'
import { colors } from '../../src/theme/tokens'
import { useTranslation } from 'react-i18next'
import { creditApi } from '../../src/api/endpoints'
import { queryKeys } from '../../src/api/queryKeys'
import { formatCount, formatUsd } from '../../src/i18n/format'
import { iapApi, iapChannel } from '../../src/features/payments/iapApi'
import { useNativeIap } from '../../src/features/payments/useNativeIap'

/**
 * Credits are digital goods. Native clients must use Google Play / Apple IAP only.
 */
export default function CreditCheckoutScreen() {
  const { t } = useTranslation()
  const router = useRouter()
  const queryClient = useQueryClient()
  const { packageId } = useLocalSearchParams<{ packageId?: string }>()
  const channel = iapChannel()
  const runtime = useQuery({ queryKey: ['iap', 'runtime'], queryFn: iapApi.runtime })
  const packages = useQuery({ queryKey: queryKeys.creditPackages, queryFn: creditApi.packages })
  const catalog = useQuery({
    queryKey: ['iap', 'catalog', channel],
    queryFn: () => iapApi.catalog(channel),
    enabled: Boolean(runtime.data?.testCheckoutAllowed || runtime.data?.liveCheckoutAllowed),
  })
  const pkg = useMemo(
    () => (packages.data ?? []).find((row) => row.id === packageId),
    [packages.data, packageId],
  )
  const mapping = useMemo(
    () => (catalog.data ?? []).find((row) => row.packageId === packageId),
    [catalog.data, packageId],
  )
  const storeIds = useMemo(() => (mapping ? [mapping.storeProductId] : []), [mapping])
  const iap = useNativeIap(storeIds)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string | null>(null)

  const checkoutAllowed = Boolean(runtime.data?.testCheckoutAllowed || runtime.data?.liveCheckoutAllowed)

  async function onPurchase() {
    if (!packageId || !mapping || !pkg) {
      setMessage(t('payments.missingPackage'))
      return
    }
    setBusy(true)
    setMessage(null)
    try {
      const order = await iapApi.createOrder(packageId, channel)
      let purchaseToken: string | undefined
      let signedTransaction: string | undefined
      let pendingPurchase: Awaited<ReturnType<typeof iap.purchaseProduct>>['pendingPurchase']
      if (iap.nativeAvailable) {
        const purchase = await iap.purchaseProduct(mapping.storeProductId, order.appAccountToken)
        purchaseToken = purchase.purchaseToken
        signedTransaction = purchase.signedTransaction
        pendingPurchase = purchase.pendingPurchase
      } else {
        throw new Error('IAP_NATIVE_UNAVAILABLE')
      }
      const verified = await iapApi.verify({
        orderNo: order.orderNo,
        channel,
        storeProductId: mapping.storeProductId,
        purchaseToken,
        signedTransaction,
      })
      if (verified.receiptId) {
        await iapApi.consumeAck(verified.receiptId, true)
      }
      if (pendingPurchase) {
        await iap.completePurchaseOnDevice(pendingPurchase)
      }
      await queryClient.invalidateQueries({ queryKey: queryKeys.creditBalance })
      setMessage(t('payments.iapSuccess'))
      router.replace('/credits')
    } catch (ex) {
      const code = ex instanceof Error ? ex.message : 'IAP_FAILED'
      if (code === 'IAP_USER_CANCELLED') {
        setMessage(t('payments.iapCancelled'))
      } else if (code === 'IAP_NATIVE_UNAVAILABLE') {
        setMessage(t('payments.iapNativeRequired'))
      } else {
        setMessage(t('payments.iapVerifyFailed'))
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <RequireAuth>
      <Screen loading={packages.isLoading || runtime.isLoading}>
        <Text style={styles.title}>{t('payments.checkout')}</Text>
        <Text style={styles.body}>{t('payments.iapNotice')}</Text>
        {!packageId ? <Text style={styles.muted}>{t('payments.missingPackage')}</Text> : null}
        {pkg ? (
          <View style={styles.card}>
            <Text style={styles.pkgName}>{pkg.name}</Text>
            <Text style={styles.meta}>
              {formatUsd(pkg.price)} · {formatCount(pkg.credits + pkg.bonusCredits, 'en')} {t('credits.creditUnit')}
            </Text>
            {mapping?.storeProductId ? (
              <Text style={styles.muted}>
                {t('payments.iapStoreProduct')}: {mapping.storeProductId}
              </Text>
            ) : null}
            {iap.products[0]?.displayPrice ? (
              <Text style={styles.muted}>
                {t('payments.iapLocalPrice')}: {iap.products[0].displayPrice}
              </Text>
            ) : null}
          </View>
        ) : null}
        {!checkoutAllowed ? <Text style={styles.warn}>{t('payments.iapDisabled')}</Text> : null}
        {!iap.nativeAvailable ? <Text style={styles.muted}>{t('payments.iapNativeRequired')}</Text> : null}
        {busy ? <ActivityIndicator color={colors.purple} style={{ marginVertical: 12 }} /> : null}
        {message ? <Text style={styles.message}>{message}</Text> : null}
        <Button
          label={t('payments.iapBuy')}
          disabled={busy || !checkoutAllowed || !mapping || !iap.nativeAvailable}
          onPress={() => void onPurchase()}
        />
        <Button label={t('payments.backToPackages')} variant="secondary" onPress={() => router.back()} />
        <Text style={styles.footer}>{Platform.OS} · {channel}</Text>
      </Screen>
    </RequireAuth>
  )
}

const styles = StyleSheet.create({
  title: { color: colors.text, fontSize: 22, fontWeight: '700', marginBottom: 12 },
  body: { color: colors.text, fontSize: 16, lineHeight: 24, marginBottom: 16 },
  card: {
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.surface,
    gap: 6,
    marginBottom: 16,
  },
  pkgName: { fontWeight: '700', color: colors.text },
  meta: { color: colors.muted },
  muted: { color: colors.muted, marginBottom: 8 },
  warn: { color: colors.dangerText, marginBottom: 8 },
  message: { color: colors.text, marginBottom: 8 },
  footer: { color: colors.muted, marginTop: 16, fontSize: 12 },
})