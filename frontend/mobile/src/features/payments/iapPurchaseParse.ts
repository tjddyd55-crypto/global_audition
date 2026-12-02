import { Platform } from 'react-native'
import type { Purchase } from 'expo-iap'

function looksLikeJws(value: string | undefined): boolean {
  if (!value) return false
  return value.startsWith('eyJ') && value.split('.').length >= 3
}

export type IapPurchaseResult = {
  productId: string
  purchaseToken?: string
  signedTransaction?: string
  transactionId?: string
  pendingPurchase?: Purchase
}

export function toIapPurchaseResult(purchase: Purchase): IapPurchaseResult {
  const transactionId = purchase.transactionId ?? undefined
  const rawToken = purchase.purchaseToken ?? undefined
  let signedTransaction: string | undefined
  let purchaseToken: string | undefined
  if (Platform.OS === 'ios') {
    const jws =
      ('jwsRepresentation' in purchase
        ? (purchase as Purchase & { jwsRepresentation?: string }).jwsRepresentation
        : undefined) ??
      ('signedTransaction' in purchase
        ? (purchase as Purchase & { signedTransaction?: string }).signedTransaction
        : undefined) ??
      (looksLikeJws(rawToken) ? rawToken : undefined)
    signedTransaction = jws
    purchaseToken = transactionId ?? (looksLikeJws(rawToken) ? undefined : rawToken)
  } else {
    purchaseToken = rawToken ?? transactionId
  }
  return {
    productId: purchase.productId,
    purchaseToken,
    signedTransaction,
    transactionId,
    pendingPurchase: purchase,
  }
}