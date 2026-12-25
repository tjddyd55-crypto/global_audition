import { useLocalSearchParams, useRouter } from 'expo-router'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { ActivityIndicator, Platform, StyleSheet, Text, View } from 'react-native'
import type { Purchase } from 'expo-iap'
import { RequireAuth } from '../../src/auth/RequireAuth'
import { Screen } from '../../src/ui/Screen'
import { Button } from '../../src/ui/Button'
import { colors } from '../../src/theme/tokens'
import { useTranslation } from 'react-i18next'
import { creditApi } from '../../src/api/endpoints'
import { queryKeys } from '../../src/api/queryKeys'
import { formatCount } from '../../src/i18n/format'
import { displayPriceForSku, storePurchaseBlocked } from '../../src/features/payments/storePrice'
import { iapApi, iapChannel, type IapOrder } from '../../src/features/payments/iapApi'
import { channelCheckoutState } from '../../src/features/payments/iapChannelCheckout'
import {
  buildCheckoutNotices,
  purchaseFailureCopy,
  type CheckoutRetry,
  type PurchaseFailureCopy,
} from '../../src/features/payments/iapCheckoutNotice'
import { IapCheckoutStatus } from '../../src/features/payments/IapCheckoutStatus'
import { useNativeIap } from '../../src/features/payments/useNativeIap'
import { parseCreditReturnPath } from '../../src/features/payments/creditReturnPath'
import {
  clearPendingIapOrder,
  loadPendingIapOrder,
  savePendingIapOrder,
} from '../../src/features/payments/iapPendingOrderStore'
import { canResumePendingPurchase, pickMatchingUnfinished } from '../../src/features/payments/iapCheckoutRecovery'

/**
 * Credits are digital goods. Native clients must use Google Play / Apple IAP only.
 */
export default function CreditCheckoutScreen() {
  const { t } = useTranslation()
  const router = useRouter()
  const queryClient = useQueryClient()
  const { packageId, returnTo } = useLocalSearchParams<{ packageId?: string; returnTo?: string }>()
  const returnPath = useMemo(() => parseCreditReturnPath(returnTo), [returnTo])
  const channel = iapChannel()
  const runtime = useQuery({ queryKey: ['iap', 'runtime'], queryFn: iapApi.runtime })
  const packages = useQuery({ queryKey: queryKeys.creditPackages, queryFn: creditApi.packages })
  const catalog = useQuery({
    queryKey: ['iap', 'catalog', channel],
    queryFn: () => iapApi.catalog(channel),
    enabled: channelCheckoutState(runtime.data, channel).checkoutAllowed,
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
  const storePrice = mapping ? displayPriceForSku(iap.products, mapping.storeProductId) : null
  const storePriceBlocked = storePurchaseBlocked({
    nativeAvailable: iap.nativeAvailable,
    ready: iap.ready,
    lookupError: iap.error,
    price: storePrice,
  })
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const [failure, setFailure] = useState<PurchaseFailureCopy | null>(null)
  const [orderEnvironment, setOrderEnvironment] = useState<'TEST' | 'LIVE' | null>(null)
  const [recoveryOffer, setRecoveryOffer] = useState(false)

  const channelCheckout = channelCheckoutState(runtime.data, channel)
  const checkoutAllowed = channelCheckout.checkoutAllowed
  const channelConfigured = channel === 'APPLE_IAP'
    ? Boolean(runtime.data?.appleConfigured)
    : Boolean(runtime.data?.googleConfigured)

  const refreshRecovery = useCallback(async () => {
    if (!mapping?.storeProductId || !packageId) {
      setRecoveryOffer(false)
      return
    }
    const pending = await loadPendingIapOrder()
    const unfinished = await iap.listUnfinishedPurchases()
    const match = pickMatchingUnfinished(pending, unfinished)
    setRecoveryOffer(
      canResumePendingPurchase(pending, packageId, mapping.storeProductId) && Boolean(match),
    )
    if (pending?.packageId === packageId) {
      setOrderEnvironment(pending.environment === 'LIVE' ? 'LIVE' : 'TEST')
    }
  }, [iap, mapping?.storeProductId, packageId])

  useEffect(() => {
    if (!iap.ready || !mapping) return
    void refreshRecovery()
  }, [iap.ready, mapping, refreshRecovery])

  const notices = buildCheckoutNotices({
    channel,
    runtimeLoaded: runtime.isSuccess,
    runtimeFailed: runtime.isError,
    testCheckoutAllowed: channelCheckout.testCheckoutAllowed,
    liveCheckoutAllowed: channelCheckout.liveCheckoutAllowed,
    channelConfigured,
    catalogLoading: catalog.isLoading,
    catalogFailed: catalog.isError,
    catalogLoaded: catalog.isSuccess,
    packageIdPresent: Boolean(packageId),
    packagesLoaded: packages.isSuccess,
    packageFound: Boolean(pkg),
    mappingFound: Boolean(mapping),
    nativeAvailable: iap.nativeAvailable,
    storeLookupPending: iap.nativeAvailable && Boolean(mapping) && !iap.ready && !iap.error,
    storeLookupFailed: iap.nativeAvailable && Boolean(mapping) && Boolean(iap.error),
    purchaseBusy: busy,
    failure,
    orderEnvironment,
    recoveryOffer,
  })

  function navigateAfterSuccess() {
    if (returnPath) {
      router.replace(returnPath)
      return
    }
    router.replace('/credits')
  }

  async function verifyAndFulfill(
    order: IapOrder,
    purchaseToken: string | undefined,
    signedTransaction: string | undefined,
    pendingPurchase?: Purchase,
  ) {
    const verified = await iapApi.verify({
      orderNo: order.orderNo,
      channel,
      storeProductId: mapping!.storeProductId,
      purchaseToken,
      signedTransaction,
    })
    if (verified.receiptId) {
      await iapApi.consumeAck(verified.receiptId, true)
    }
    if (pendingPurchase) {
      await iap.completePurchaseOnDevice(pendingPurchase)
    }
    await clearPendingIapOrder()
    await queryClient.invalidateQueries({ queryKey: queryKeys.creditBalance })
    setMessage(t('payments.iapSuccess'))
    setRecoveryOffer(false)
    navigateAfterSuccess()
  }

  function onRetry(action: CheckoutRetry) {
    setFailure(null)
    if (action === 'runtime') {
      void runtime.refetch()
      return
    }
    if (action === 'catalog') {
      void catalog.refetch()
      return
    }
    if (action === 'store-products') {
      iap.reloadProducts()
      return
    }
    if (action === 'resume-verify') {
      void resumePendingVerification()
    }
  }

  async function persistOrder(order: IapOrder) {
    const env = order.environment === 'LIVE' ? 'LIVE' : 'TEST'
    setOrderEnvironment(env)
    await savePendingIapOrder({
      orderNo: order.orderNo,
      packageId: packageId!,
      channel,
      storeProductId: mapping!.storeProductId,
      environment: env,
      savedAt: new Date().toISOString(),
    })
  }

  async function resumePendingVerification() {
    if (!packageId || !mapping || !pkg) return
    setBusy(true)
    setMessage(null)
    setFailure(null)
    try {
      const pending = await loadPendingIapOrder()
      const unfinished = await iap.listUnfinishedPurchases()
      const match = pickMatchingUnfinished(pending, unfinished)
      if (!match) {
        throw new Error('IAP_VERIFY_FAILED')
      }
      const order: IapOrder = {
        orderNo: match.pending.orderNo,
        status: 'READY',
        packageId: match.pending.packageId,
        storeProductId: match.pending.storeProductId,
        appAccountToken: '',
        credits: pkg.credits,
        bonusCredits: pkg.bonusCredits,
        environment: match.pending.environment,
      }
      await verifyAndFulfill(
        order,
        match.purchase.purchaseToken,
        match.purchase.signedTransaction,
        match.purchase.pendingPurchase,
      )
    } catch (ex) {
      setFailure(purchaseFailureCopy(ex))
    } finally {
      setBusy(false)
    }
  }

  async function onPurchase() {
    if (!packageId || !mapping || !pkg || storePriceBlocked) {
      setMessage(storePriceBlocked ? t('credits.storePriceBlocked') : t('payments.missingPackage'))
      return
    }
    if (busy || recoveryOffer) {
      return
    }
    setBusy(true)
    setMessage(null)
    setFailure(null)
    try {
      const order = await iapApi.createOrder(packageId, channel)
      await persistOrder(order)
      let purchaseToken: string | undefined
      let signedTransaction: string | undefined
      let pendingPurchase: Purchase | undefined
      if (iap.nativeAvailable) {
        const purchase = await iap.purchaseProduct(mapping.storeProductId, order.appAccountToken)
        purchaseToken = purchase.purchaseToken
        signedTransaction = purchase.signedTransaction
        pendingPurchase = purchase.pendingPurchase
      } else {
        throw new Error('IAP_NATIVE_UNAVAILABLE')
      }
      await verifyAndFulfill(order, purchaseToken, signedTransaction, pendingPurchase)
    } catch (ex) {
      setFailure(purchaseFailureCopy(ex))
      void refreshRecovery()
    } finally {
      setBusy(false)
    }
  }

  return (
    <RequireAuth>
      <Screen loading={packages.isLoading || runtime.isLoading}>
        <Text style={styles.title} testID="credits-checkout">{t('payments.checkout')}</Text>
        <Text style={styles.body}>{t('payments.iapNotice')}</Text>
        <IapCheckoutStatus notices={notices} onRetry={onRetry} />
        {pkg ? (
          <View style={styles.card}>
            <Text style={styles.pkgName}>{pkg.name}</Text>
            <Text style={styles.meta}>
              {formatCount(pkg.credits + pkg.bonusCredits, 'en')} {t('credits.creditUnit')}
            </Text>
            {storePrice ? (
              <Text style={styles.meta} testID="credits-checkout-price">
                {t('credits.chargedAmount')}: {storePrice}
              </Text>
            ) : (
              <Text style={styles.meta}>{t('credits.storePriceBlocked')}</Text>
            )}
            {mapping?.storeProductId ? (
              <Text style={styles.muted} testID="credits-checkout-sku">
                {t('payments.iapStoreProduct')}: {mapping.storeProductId}
              </Text>
            ) : null}
          </View>
        ) : null}
        {busy ? <ActivityIndicator color={colors.purple} style={{ marginVertical: 12 }} /> : null}
        {message ? <Text style={styles.message}>{message}</Text> : null}
        {message && returnPath ? (
          <Button label={t('payments.returnToApply')} variant="secondary" onPress={() => router.replace(returnPath)} />
        ) : null}
        <Button
          label={t('payments.iapBuy')}
          disabled={busy || recoveryOffer || !checkoutAllowed || !mapping || !iap.nativeAvailable || storePriceBlocked}
          onPress={() => void onPurchase()}
        />
        <Button testID="credits-checkout-back" label={t('payments.backToPackages')} variant="secondary" onPress={() => router.back()} />
        <Text style={styles.footer}>{t('credits.supportHint')}</Text>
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
  message: { color: colors.text, marginBottom: 8 },
  footer: { color: colors.muted, marginTop: 16, fontSize: 12 },
})