import { mapStorePurchaseError } from './iapStoreError'

describe('mapStorePurchaseError', () => {
  it('maps cancel, pending, and duplicate store codes without treating them as server verification', () => {
    expect(mapStorePurchaseError('user-cancelled')).toBe('IAP_USER_CANCELLED')
    expect(mapStorePurchaseError('pending')).toBe('IAP_STORE_PENDING')
    expect(mapStorePurchaseError('deferred-payment')).toBe('IAP_STORE_PENDING')
    expect(mapStorePurchaseError('purchase-in-progress')).toBe('IAP_STORE_PENDING')
    expect(mapStorePurchaseError('already-owned')).toBe('IAP_ALREADY_OWNED')
    expect(mapStorePurchaseError('duplicate-purchase')).toBe('IAP_ALREADY_OWNED')
  })

  it('maps product lookup and billing connectivity separately from an unknown store failure', () => {
    expect(mapStorePurchaseError('sku-not-found')).toBe('IAP_STORE_PRODUCT_UNAVAILABLE')
    expect(mapStorePurchaseError('query-product')).toBe('IAP_STORE_PRODUCT_UNAVAILABLE')
    expect(mapStorePurchaseError('network-error')).toBe('IAP_STORE_UNAVAILABLE')
    expect(mapStorePurchaseError('billing-unavailable')).toBe('IAP_STORE_UNAVAILABLE')
    expect(mapStorePurchaseError(undefined)).toBe('IAP_STORE_REQUEST_FAILED')
    expect(mapStorePurchaseError('unknown')).toBe('IAP_STORE_REQUEST_FAILED')
  })
})
