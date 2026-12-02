/** 스토어 SDK가 돌려주는 오류를 화면용 코드로만 바꾼다. 결제 승인·지급은 바꾸지 않는다. */
const BY_STORE_CODE: Record<string, MappedStoreFailure> = {
  'user-cancelled': 'IAP_USER_CANCELLED',
  pending: 'IAP_STORE_PENDING',
  'deferred-payment': 'IAP_STORE_PENDING',
  'purchase-in-progress': 'IAP_STORE_PENDING',
  'already-owned': 'IAP_ALREADY_OWNED',
  'duplicate-purchase': 'IAP_ALREADY_OWNED',
  'item-unavailable': 'IAP_STORE_PRODUCT_UNAVAILABLE',
  'sku-not-found': 'IAP_STORE_PRODUCT_UNAVAILABLE',
  'query-product': 'IAP_STORE_PRODUCT_UNAVAILABLE',
  'empty-sku-list': 'IAP_STORE_PRODUCT_UNAVAILABLE',
  'network-error': 'IAP_STORE_UNAVAILABLE',
  'billing-unavailable': 'IAP_STORE_UNAVAILABLE',
  'iap-not-available': 'IAP_STORE_UNAVAILABLE',
  'service-disconnected': 'IAP_STORE_UNAVAILABLE',
  'service-error': 'IAP_STORE_UNAVAILABLE',
  'service-timeout': 'IAP_STORE_UNAVAILABLE',
  'connection-closed': 'IAP_STORE_UNAVAILABLE',
  'init-connection': 'IAP_STORE_UNAVAILABLE',
}

export type MappedStoreFailure =
  | 'IAP_USER_CANCELLED'
  | 'IAP_STORE_PENDING'
  | 'IAP_ALREADY_OWNED'
  | 'IAP_STORE_PRODUCT_UNAVAILABLE'
  | 'IAP_STORE_UNAVAILABLE'
  | 'IAP_STORE_REQUEST_FAILED'

export function mapStorePurchaseError(code: string | undefined): MappedStoreFailure {
  if (!code) return 'IAP_STORE_REQUEST_FAILED'
  return BY_STORE_CODE[code] ?? 'IAP_STORE_REQUEST_FAILED'
}
