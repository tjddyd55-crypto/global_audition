import fs from 'fs'
import path from 'path'

describe('native credit checkout policy', () => {
  const source = fs.readFileSync(path.join(__dirname, '../../../app/credits/checkout.tsx'), 'utf8')

  it('does not launch an external payment gateway', () => {
    expect(source).not.toContain('buildTossCheckoutHtml')
    expect(source).not.toContain('TOSS_PAYMENTS')
    expect(source).not.toContain('paypal')
    expect(source).toContain('iapNotice')
  })

  it('keeps verify, device finish, and balance refresh in that order', () => {
    const verifyAt = source.indexOf('await iapApi.verify(')
    const finishAt = source.indexOf('await iap.completePurchaseOnDevice(pendingPurchase)')
    const balanceAt = source.indexOf('queryKeys.creditBalance')
    const successAt = source.indexOf("t('payments.iapSuccess')")
    expect(verifyAt).toBeGreaterThan(0)
    expect(finishAt).toBeGreaterThan(verifyAt)
    expect(balanceAt).toBeGreaterThan(finishAt)
    expect(successAt).toBeGreaterThan(balanceAt)
    expect(source).toContain(
      'disabled={busy || recoveryOffer || !checkoutAllowed || !mapping || !iap.nativeAvailable || storePriceBlocked}',
    )
    expect(source).toContain('parseCreditReturnPath')
    expect(source).toContain('purchaseFailureCopy')
  })

  it('does not move receipt verification into the store hook', () => {
    const hook = fs.readFileSync(path.join(__dirname, 'useNativeIap.ts'), 'utf8')
    expect(hook).toContain('mapStorePurchaseError')
    expect(hook).toContain('finishTransaction')
    expect(hook).toContain('reloadProducts')
    expect(hook).not.toContain('iapApi.verify')
    expect(hook).not.toContain('creditBalance')
  })
})