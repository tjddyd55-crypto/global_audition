import type { MappedStoreFailure } from './iapStoreError'

export type IapChannelName = 'GOOGLE_PLAY' | 'APPLE_IAP'

export type PurchaseFailureCode = MappedStoreFailure | 'IAP_NATIVE_UNAVAILABLE' | 'IAP_PRODUCT_MISMATCH' | 'IAP_VERIFY_FAILED'

export type PurchaseFailureCopy = {
  code: PurchaseFailureCode
  messageKey: string
  hintKey?: string
}

export type CheckoutRetry = 'runtime' | 'catalog' | 'store-products' | 'resume-verify'

export type CheckoutNotice = {
  id: string
  messageKey: string
  hintKey?: string
  values?: Record<string, string>
  tone: 'info' | 'warn' | 'pending' | 'muted'
  retry?: CheckoutRetry
}

export type CheckoutNoticeInput = {
  channel: IapChannelName
  runtimeLoaded: boolean
  runtimeFailed: boolean
  testCheckoutAllowed: boolean
  liveCheckoutAllowed: boolean
  channelConfigured: boolean
  catalogLoading: boolean
  catalogFailed: boolean
  catalogLoaded: boolean
  packageIdPresent: boolean
  packagesLoaded: boolean
  packageFound: boolean
  mappingFound: boolean
  nativeAvailable: boolean
  storeLookupPending: boolean
  storeLookupFailed: boolean
  purchaseBusy: boolean
  failure: PurchaseFailureCopy | null
  orderEnvironment?: 'TEST' | 'LIVE' | null
  recoveryOffer?: boolean
}

const FAILURE_MESSAGE: Record<PurchaseFailureCode, string> = {
  IAP_USER_CANCELLED: 'payments.iapCancelled',
  IAP_NATIVE_UNAVAILABLE: 'payments.iapNativeRequired',
  IAP_STORE_PENDING: 'payments.iapPendingStore',
  IAP_ALREADY_OWNED: 'payments.iapAlreadyOwned',
  IAP_STORE_PRODUCT_UNAVAILABLE: 'payments.iapStoreProductUnavailable',
  IAP_STORE_UNAVAILABLE: 'payments.iapStoreUnavailable',
  IAP_STORE_REQUEST_FAILED: 'payments.iapStoreRequestFailed',
  IAP_PRODUCT_MISMATCH: 'payments.iapProductMismatch',
  IAP_VERIFY_FAILED: 'payments.iapVerifyFailed',
}

const RETRY_HINT: Partial<Record<PurchaseFailureCode, string>> = {
  IAP_USER_CANCELLED: 'payments.iapCancelledHint',
  IAP_STORE_PRODUCT_UNAVAILABLE: 'payments.iapStoreRetryHint',
  IAP_STORE_UNAVAILABLE: 'payments.iapStoreRetryHint',
  IAP_STORE_REQUEST_FAILED: 'payments.iapStoreRetryHint',
}

const KNOWN_FAILURE = new Set<string>(Object.keys(FAILURE_MESSAGE))

export function iapChannelLabel(channel: IapChannelName): string {
  return channel === 'APPLE_IAP' ? 'App Store' : 'Google Play'
}

export function classifyPurchaseFailure(error: unknown): PurchaseFailureCode {
  const raw = error instanceof Error ? error.message : ''
  if (raw === 'IAP_REQUEST_FAILED' || raw === 'IAP_PURCHASE_PARSE_FAILED') return 'IAP_STORE_REQUEST_FAILED'
  if (KNOWN_FAILURE.has(raw)) return raw as PurchaseFailureCode
  return 'IAP_VERIFY_FAILED'
}

export function purchaseFailureCopy(error: unknown): PurchaseFailureCopy {
  const code = classifyPurchaseFailure(error)
  const hintKey = RETRY_HINT[code]
  return hintKey
    ? { code, messageKey: FAILURE_MESSAGE[code], hintKey }
    : { code, messageKey: FAILURE_MESSAGE[code] }
}

export function encouragesAnotherPayment(copy: PurchaseFailureCopy): boolean {
  return Boolean(RETRY_HINT[copy.code])
}

export function buildCheckoutNotices(input: CheckoutNoticeInput): CheckoutNotice[] {
  return [
    testCheckoutNotice(input),
    liveCheckoutNotice(input),
    orderEnvironmentNotice(input),
    recoveryNotice(input),
    runtimeNotice(input),
    channelNotice(input),
    catalogNotice(input),
    packageNotice(input),
    mappingNotice(input),
    nativeNotice(input),
    storeLookupNotice(input),
    waitingNotice(input),
    failureNotice(input),
  ].filter((notice): notice is CheckoutNotice => notice != null)
}

function testCheckoutNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.runtimeLoaded || !input.testCheckoutAllowed) return null
  return { id: 'test-checkout', messageKey: 'payments.iapTestCheckout', tone: 'info' }
}

function liveCheckoutNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.runtimeLoaded || !input.liveCheckoutAllowed) return null
  return { id: 'live-checkout', messageKey: 'payments.iapLiveCheckout', tone: 'warn' }
}

function orderEnvironmentNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (input.orderEnvironment === 'TEST') {
    return { id: 'order-env-test', messageKey: 'payments.iapOrderEnvTest', tone: 'info' }
  }
  if (input.orderEnvironment === 'LIVE') {
    return { id: 'order-env-live', messageKey: 'payments.iapOrderEnvLive', tone: 'warn' }
  }
  return null
}

function recoveryNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.recoveryOffer || input.purchaseBusy) return null
  return {
    id: 'recovery',
    messageKey: 'payments.iapRecoveryOffer',
    tone: 'pending',
    retry: 'resume-verify',
  }
}

function runtimeNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (input.runtimeFailed) {
    return { id: 'runtime', messageKey: 'payments.iapRuntimeFailed', tone: 'warn', retry: 'runtime' }
  }
  if (input.runtimeLoaded && !checkoutAllowed(input)) {
    return { id: 'disabled', messageKey: 'payments.iapDisabled', tone: 'warn' }
  }
  return null
}

function channelNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.runtimeLoaded || checkoutAllowed(input) || input.channelConfigured) return null
  return {
    id: 'channel',
    messageKey: 'payments.iapChannelInactive',
    values: { channel: iapChannelLabel(input.channel) },
    tone: 'warn',
  }
}

function catalogNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!checkoutAllowed(input)) return null
  if (input.catalogLoading) {
    return { id: 'catalog-wait', messageKey: 'payments.iapCatalogWaiting', tone: 'pending' }
  }
  if (input.catalogFailed) {
    return { id: 'catalog', messageKey: 'payments.iapCatalogFailed', tone: 'warn', retry: 'catalog' }
  }
  return null
}

function packageNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.packageIdPresent) {
    return { id: 'missing-package', messageKey: 'payments.missingPackage', tone: 'muted' }
  }
  if (input.packagesLoaded && !input.packageFound) {
    return { id: 'package-missing', messageKey: 'payments.packageNotFound', tone: 'warn' }
  }
  return null
}

function mappingNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.packageFound || !input.catalogLoaded || input.mappingFound || !checkoutAllowed(input)) return null
  return { id: 'mapping', messageKey: 'payments.iapMappingMissing', tone: 'warn', retry: 'catalog' }
}

function nativeNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (input.nativeAvailable) return null
  return { id: 'native', messageKey: 'payments.iapNativeRequired', tone: 'muted' }
}

function storeLookupNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.nativeAvailable || !input.mappingFound) return null
  if (input.storeLookupFailed) {
    return { id: 'store-lookup', messageKey: 'payments.iapStoreLookupFailed', tone: 'warn', retry: 'store-products' }
  }
  if (input.storeLookupPending) {
    return { id: 'store-lookup-wait', messageKey: 'payments.iapStoreLookupWaiting', tone: 'pending' }
  }
  return null
}

function waitingNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.purchaseBusy) return null
  return { id: 'waiting', messageKey: 'payments.iapWaiting', tone: 'pending' }
}

function failureNotice(input: CheckoutNoticeInput): CheckoutNotice | null {
  if (!input.failure || input.purchaseBusy) return null
  return {
    id: 'failure',
    messageKey: input.failure.messageKey,
    hintKey: input.failure.hintKey,
    tone: failureTone(input.failure.code),
  }
}

function failureTone(code: PurchaseFailureCode): CheckoutNotice['tone'] {
  if (code === 'IAP_USER_CANCELLED' || code === 'IAP_NATIVE_UNAVAILABLE') return 'muted'
  if (code === 'IAP_STORE_PENDING') return 'pending'
  return 'warn'
}

function checkoutAllowed(input: CheckoutNoticeInput): boolean {
  return input.testCheckoutAllowed || input.liveCheckoutAllowed
}
