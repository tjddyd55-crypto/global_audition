import {
  buildCheckoutNotices,
  encouragesAnotherPayment,
  purchaseFailureCopy,
  type CheckoutNoticeInput,
} from './iapCheckoutNotice'

function readyCheckout(overrides: Partial<CheckoutNoticeInput> = {}): CheckoutNoticeInput {
  return {
    channel: 'GOOGLE_PLAY',
    runtimeLoaded: true,
    runtimeFailed: false,
    testCheckoutAllowed: false,
    liveCheckoutAllowed: true,
    channelConfigured: true,
    catalogLoading: false,
    catalogFailed: false,
    catalogLoaded: true,
    packageIdPresent: true,
    packagesLoaded: true,
    packageFound: true,
    mappingFound: true,
    nativeAvailable: true,
    storeLookupPending: false,
    storeLookupFailed: false,
    purchaseBusy: false,
    failure: null,
    ...overrides,
  }
}

describe('checkout status copy', () => {
  it('labels a test checkout as sandbox even when live is also allowed', () => {
    const notices = buildCheckoutNotices(readyCheckout({ testCheckoutAllowed: true, liveCheckoutAllowed: true }))
    expect(notices.map((notice) => notice.messageKey)).toContain('payments.iapTestCheckout')
    expect(notices.map((notice) => notice.messageKey)).not.toContain('payments.iapDisabled')
  })

  it('does not call a live-only checkout a sandbox purchase', () => {
    const notices = buildCheckoutNotices(readyCheckout())
    expect(notices.map((notice) => notice.messageKey)).not.toContain('payments.iapTestCheckout')
    expect(notices.map((notice) => notice.messageKey)).toContain('payments.iapLiveCheckout')
  })

  it('shows server order environment after createOrder', () => {
    const live = buildCheckoutNotices(readyCheckout({ orderEnvironment: 'LIVE' }))
    const test = buildCheckoutNotices(readyCheckout({ testCheckoutAllowed: true, orderEnvironment: 'TEST' }))
    expect(live.some((notice) => notice.messageKey === 'payments.iapOrderEnvLive')).toBe(true)
    expect(test.some((notice) => notice.messageKey === 'payments.iapOrderEnvTest')).toBe(true)
  })

  it('offers resume-verify when unfinished purchase recovery is available', () => {
    const notices = buildCheckoutNotices(readyCheckout({ recoveryOffer: true }))
    expect(notices.find((notice) => notice.id === 'recovery')?.retry).toBe('resume-verify')
  })

  it('offers a runtime retry instead of a disabled-channel message when the check failed', () => {
    const notices = buildCheckoutNotices(readyCheckout({
      runtimeLoaded: false,
      runtimeFailed: true,
      liveCheckoutAllowed: false,
    }))
    expect(notices).toEqual([
      expect.objectContaining({ messageKey: 'payments.iapRuntimeFailed', retry: 'runtime' }),
    ])
  })

  it('explains a turned-off store channel without offering another payment method', () => {
    const notices = buildCheckoutNotices(readyCheckout({
      channel: 'APPLE_IAP',
      liveCheckoutAllowed: false,
      channelConfigured: false,
    }))
    const channel = notices.find((notice) => notice.id === 'channel')
    expect(notices.map((notice) => notice.messageKey)).toEqual([
      'payments.iapDisabled',
      'payments.iapChannelInactive',
    ])
    expect(channel?.values).toEqual({ channel: 'App Store' })
    expect(channel?.retry).toBeUndefined()
  })

  it('shows catalog, mapping, and store lookup retries that do not start a purchase', () => {
    const catalog = buildCheckoutNotices(readyCheckout({ catalogLoaded: false, catalogFailed: true, mappingFound: false }))
    const mapping = buildCheckoutNotices(readyCheckout({ mappingFound: false }))
    const lookup = buildCheckoutNotices(readyCheckout({ storeLookupFailed: true }))
    expect(catalog.find((notice) => notice.id === 'catalog')?.retry).toBe('catalog')
    expect(mapping.find((notice) => notice.id === 'mapping')?.retry).toBe('catalog')
    expect(lookup.find((notice) => notice.id === 'store-lookup')?.retry).toBe('store-products')
  })

  it('shows waiting copy while a purchase or store lookup is in progress', () => {
    const pendingLookup = buildCheckoutNotices(readyCheckout({ storeLookupPending: true }))
    const purchasing = buildCheckoutNotices(readyCheckout({ purchaseBusy: true, failure: purchaseFailureCopy(new Error('IAP_USER_CANCELLED')) }))
    expect(pendingLookup.map((notice) => notice.messageKey)).toContain('payments.iapStoreLookupWaiting')
    expect(purchasing.map((notice) => notice.messageKey)).toContain('payments.iapWaiting')
    expect(purchasing.map((notice) => notice.messageKey)).not.toContain('payments.iapCancelled')
  })

  it('keeps cancel retryable and tells pending or already-owned purchases not to pay again', () => {
    const cancelled = purchaseFailureCopy(new Error('IAP_USER_CANCELLED'))
    const pending = purchaseFailureCopy(new Error('IAP_STORE_PENDING'))
    const owned = purchaseFailureCopy(new Error('IAP_ALREADY_OWNED'))
    const verify = purchaseFailureCopy(new Error('잔액 검증 실패'))
    expect(encouragesAnotherPayment(cancelled)).toBe(true)
    expect(cancelled.hintKey).toBe('payments.iapCancelledHint')
    expect(encouragesAnotherPayment(pending)).toBe(false)
    expect(encouragesAnotherPayment(owned)).toBe(false)
    expect(verify).toEqual({ code: 'IAP_VERIFY_FAILED', messageKey: 'payments.iapVerifyFailed' })
  })
})
