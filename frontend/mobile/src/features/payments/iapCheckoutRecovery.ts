import type { IapPurchaseResult } from './iapPurchaseParse'
import type { PendingIapOrder } from './iapPendingOrderStore'

export function pickMatchingUnfinished(
  pending: PendingIapOrder | null,
  unfinished: IapPurchaseResult[],
): { pending: PendingIapOrder; purchase: IapPurchaseResult } | null {
  if (!pending) return null
  const purchase = unfinished.find((row) => row.productId === pending.storeProductId)
  if (!purchase) return null
  return { pending, purchase }
}

export function canResumePendingPurchase(
  pending: PendingIapOrder | null,
  packageId: string | undefined,
  storeProductId: string | undefined,
): boolean {
  if (!pending || !packageId || !storeProductId) return false
  return pending.packageId === packageId && pending.storeProductId === storeProductId
}