import { CUSTOMER_PAY_LOCALES, CUSTOMER_PAY_MESSAGES } from '../messages'

describe('customer payment link locales', () => {
  it('exposes eight locales with title keys', () => {
    expect(CUSTOMER_PAY_LOCALES).toHaveLength(8)
    for (const loc of CUSTOMER_PAY_LOCALES) {
      expect(CUSTOMER_PAY_MESSAGES[loc].title.length).toBeGreaterThan(0)
      expect(CUSTOMER_PAY_MESSAGES[loc].payCta.length).toBeGreaterThan(0)
    }
  })
})