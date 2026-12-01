/** @jest-environment node */

jest.mock('react-native', () => ({ Platform: { OS: 'ios' } }))

import { toIapPurchaseResult } from './iapPurchaseParse'

describe('toIapPurchaseResult', () => {
  it('splits iOS JWS from transaction id', () => {
    const result = toIapPurchaseResult({
      productId: 'credits_10',
      transactionId: 'tx-123',
      purchaseToken: 'eyJhbGciOiJIUzI1NiJ9.eyJhIjoxfQ.sig.more',
    } as never)
    expect(result.signedTransaction).toContain('eyJ')
    expect(result.purchaseToken).toBe('tx-123')
  })
})