import { canResumePendingPurchase, pickMatchingUnfinished } from './iapCheckoutRecovery'
import type { PendingIapOrder } from './iapPendingOrderStore'

const pending: PendingIapOrder = {
  orderNo: 'ORD-abc',
  packageId: 'pkg-1',
  channel: 'GOOGLE_PLAY',
  storeProductId: 'sku.test',
  environment: 'TEST',
  savedAt: new Date().toISOString(),
}

describe('iapCheckoutRecovery', () => {
  it('matches unfinished store purchase to saved order', () => {
    const match = pickMatchingUnfinished(pending, [
      { productId: 'other', purchaseToken: 't1' },
      { productId: 'sku.test', purchaseToken: 't2' },
    ])
    expect(match?.pending.orderNo).toBe('ORD-abc')
    expect(match?.purchase.purchaseToken).toBe('t2')
  })

  it('guards resume to same package mapping', () => {
    expect(canResumePendingPurchase(pending, 'pkg-1', 'sku.test')).toBe(true)
    expect(canResumePendingPurchase(pending, 'pkg-2', 'sku.test')).toBe(false)
    expect(canResumePendingPurchase(null, 'pkg-1', 'sku.test')).toBe(false)
  })
})