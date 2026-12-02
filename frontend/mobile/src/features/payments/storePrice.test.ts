import { displayPriceForSku, storePurchaseBlocked } from './storePrice'

describe('store price gate', () => {
  it('uses only the matching store display price', () => {
    expect(displayPriceForSku([{ id: 'credits_010', displayPrice: '₩15,000' }], 'credits_010')).toBe('₩15,000')
    expect(displayPriceForSku([{ id: 'credits_010', displayPrice: '  ' }], 'credits_010')).toBeNull()
    expect(displayPriceForSku([{ id: 'other', displayPrice: '$1' }], 'credits_010')).toBeNull()
  })

  it('blocks the product when the store price lookup fails or is missing', () => {
    expect(storePurchaseBlocked({ nativeAvailable: true, ready: true, lookupError: 'fail', price: '$1' })).toBe(true)
    expect(storePurchaseBlocked({ nativeAvailable: true, ready: true, lookupError: null, price: null })).toBe(true)
    expect(storePurchaseBlocked({ nativeAvailable: true, ready: false, lookupError: null, price: null })).toBe(true)
    expect(storePurchaseBlocked({ nativeAvailable: false, ready: true, lookupError: null, price: '$1' })).toBe(true)
    expect(storePurchaseBlocked({ nativeAvailable: true, ready: true, lookupError: null, price: '$5.99' })).toBe(false)
  })
})
