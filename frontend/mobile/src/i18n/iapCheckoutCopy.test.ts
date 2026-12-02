import { applyIapCheckoutCopy, iapCheckoutCopyKeys, iapCheckoutCopyLocales, iapCheckoutCopyText } from './iapCheckoutCopy'

describe('iap checkout copy', () => {
  const keys = iapCheckoutCopyKeys()

  it('covers the 8 primary locales with the same non-empty keys', () => {
    expect(iapCheckoutCopyLocales()).toEqual(['ko', 'en', 'mn', 'km', 'uz', 'zh-CN', 'zh-TW', 'ja'])
    expect(keys.length).toBeGreaterThan(10)
    for (const locale of iapCheckoutCopyLocales()) {
      for (const key of keys) {
        const text = iapCheckoutCopyText(locale, key)
        expect(text.trim().length).toBeGreaterThan(0)
        expect(text).not.toBe(key)
        expect(text).not.toBe(`payments.${key}`)
        expect(text.toLowerCase()).not.toContain('toss')
        expect(text.toLowerCase()).not.toContain('paypal')
        expect(text).not.toContain('http')
      }
    }
  })

  it('adds status copy without replacing an existing payment string', () => {
    const resources = applyIapCheckoutCopy({
      ko: { translation: { payments: { iapBuy: '스토어에서 구매' } } },
      en: { translation: {} },
    })
    const korean = resources.ko?.translation as { payments: { iapBuy: string; iapTestCheckout: string } }
    const english = resources.en?.translation as { payments: { iapTestCheckout: string } }
    expect(korean.payments.iapBuy).toBe('스토어에서 구매')
    expect(korean.payments.iapTestCheckout).toContain('테스트')
    expect(english.payments.iapTestCheckout).toContain('sandbox')
  })
})
