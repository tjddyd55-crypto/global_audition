import { useCallback, useEffect, useMemo, useState } from 'react'
import { Platform } from 'react-native'
import Constants from 'expo-constants'
import {
  ErrorCode,
  fetchProducts,
  initConnection,
  purchaseErrorListener,
  purchaseUpdatedListener,
  requestPurchase,
  finishTransaction,
  type Product,
  type Purchase,
} from 'expo-iap'

function isExpoGo(): boolean {
  return Constants.appOwnership === 'expo'
}

export type IapPurchaseResult = {
  productId: string
  purchaseToken?: string
  signedTransaction?: string
}

export function useNativeIap(storeProductIds: string[]) {
  const [ready, setReady] = useState(false)
  const [products, setProducts] = useState<Product[]>([])
  const [error, setError] = useState<string | null>(null)
  const nativeAvailable = Platform.OS !== 'web' && !isExpoGo()
  const skus = useMemo(() => storeProductIds.filter(Boolean), [storeProductIds])

  useEffect(() => {
    if (!nativeAvailable || skus.length === 0) {
      return
    }
    let purchaseSub: { remove: () => void } | undefined
    let errorSub: { remove: () => void } | undefined
    let cancelled = false
    void (async () => {
      try {
        await initConnection()
        const loaded = await fetchProducts({ skus, type: 'in-app' })
        if (!cancelled) {
          const rows = (loaded ?? []) as Product[]
          setProducts(rows.filter((row) => row.type === 'in-app'))
          setReady(true)
        }
      } catch (ex) {
        if (!cancelled) {
          setError(ex instanceof Error ? ex.message : 'IAP_INIT_FAILED')
        }
      }
    })()
    purchaseSub = purchaseUpdatedListener(() => {
      /* handled per purchase call */
    })
    errorSub = purchaseErrorListener((err) => {
      if (err.code !== ErrorCode.UserCancelled) {
        setError(err.message ?? err.code)
      }
    })
    return () => {
      cancelled = true
      purchaseSub?.remove()
      errorSub?.remove()
    }
  }, [nativeAvailable, skus.join('|')])

  const purchaseProduct = useCallback(
    (storeProductId: string, appAccountToken: string): Promise<IapPurchaseResult> => {
      if (!nativeAvailable) {
        return Promise.reject(new Error('IAP_NATIVE_UNAVAILABLE'))
      }
      return new Promise((resolve, reject) => {
        const updateSub = purchaseUpdatedListener(async (purchase: Purchase) => {
          updateSub.remove()
          try {
            if (purchase.productId !== storeProductId) {
              reject(new Error('IAP_PRODUCT_MISMATCH'))
              return
            }
            await finishTransaction({ purchase, isConsumable: true })
            resolve({
              productId: purchase.productId,
              purchaseToken: purchase.purchaseToken ?? purchase.transactionId ?? undefined,
              signedTransaction:
                'signedTransaction' in purchase
                  ? (purchase as Purchase & { signedTransaction?: string }).signedTransaction
                  : undefined,
            })
          } catch (ex) {
            reject(ex instanceof Error ? ex : new Error('IAP_FINISH_FAILED'))
          }
        })
        const errSub = purchaseErrorListener((err) => {
          errSub.remove()
          if (err.code === ErrorCode.UserCancelled) {
            reject(new Error('IAP_USER_CANCELLED'))
            return
          }
          reject(new Error(err.message ?? err.code))
        })
        void requestPurchase({
          type: 'in-app',
          request: Platform.OS === 'ios'
            ? { apple: { sku: storeProductId, appAccountToken } }
            : { google: { skus: [storeProductId], obfuscatedAccountId: appAccountToken } },
        }).catch((ex) => {
          updateSub.remove()
          errSub.remove()
          reject(ex instanceof Error ? ex : new Error('IAP_REQUEST_FAILED'))
        })
      })
    },
    [nativeAvailable],
  )

  return { ready, products, error, nativeAvailable, purchaseProduct }
}