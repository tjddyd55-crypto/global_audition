import { useCallback, useEffect, useMemo, useState } from 'react'
import { Platform } from 'react-native'
import Constants from 'expo-constants'
import {
  fetchProducts,
  initConnection,
  purchaseErrorListener,
  purchaseUpdatedListener,
  requestPurchase,
  finishTransaction,
  getAvailablePurchases,
  type Product,
  type Purchase,
} from 'expo-iap'
import { toIapPurchaseResult, type IapPurchaseResult } from './iapPurchaseParse'
import { mapStorePurchaseError } from './iapStoreError'

export type { IapPurchaseResult } from './iapPurchaseParse'

function isExpoGo(): boolean {
  return Constants.appOwnership === 'expo'
}

export function useNativeIap(storeProductIds: string[]) {
  const [ready, setReady] = useState(false)
  const [products, setProducts] = useState<Product[]>([])
  const [error, setError] = useState<string | null>(null)
  const [loadGeneration, setLoadGeneration] = useState(0)
  const nativeAvailable = Platform.OS !== 'web' && !isExpoGo()
  const skus = useMemo(() => storeProductIds.filter(Boolean), [storeProductIds])

  useEffect(() => {
    if (!nativeAvailable || skus.length === 0) {
      return
    }
    let purchaseSub: { remove: () => void } | undefined
    let cancelled = false
    setError(null)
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
    return () => {
      cancelled = true
      purchaseSub?.remove()
    }
  }, [nativeAvailable, skus.join('|'), loadGeneration])

  const purchaseProduct = useCallback(
    (storeProductId: string, appAccountToken: string): Promise<IapPurchaseResult> => {
      if (!nativeAvailable) {
        return Promise.reject(new Error('IAP_NATIVE_UNAVAILABLE'))
      }
      return new Promise((resolve, reject) => {
        const updateSub = purchaseUpdatedListener((purchase: Purchase) => {
          updateSub.remove()
          try {
            if (purchase.productId !== storeProductId) {
              reject(new Error('IAP_PRODUCT_MISMATCH'))
              return
            }
            resolve(toIapPurchaseResult(purchase))
          } catch (ex) {
            reject(ex instanceof Error ? ex : new Error('IAP_PURCHASE_PARSE_FAILED'))
          }
        })
        const errSub = purchaseErrorListener((err) => {
          errSub.remove()
          reject(new Error(mapStorePurchaseError(err.code)))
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

  const completePurchaseOnDevice = useCallback(async (purchase: Purchase) => {
    await finishTransaction({ purchase, isConsumable: true })
  }, [])

  const reloadProducts = useCallback(() => {
    setError(null)
    setReady(false)
    setLoadGeneration((current) => current + 1)
  }, [])

  const listUnfinishedPurchases = useCallback(async (): Promise<IapPurchaseResult[]> => {
    if (!nativeAvailable) {
      return []
    }
    const pending = await getAvailablePurchases()
    return (pending ?? []).map((row) => toIapPurchaseResult(row))
  }, [nativeAvailable])

  return {
    ready,
    products,
    error,
    nativeAvailable,
    purchaseProduct,
    completePurchaseOnDevice,
    listUnfinishedPurchases,
    reloadProducts,
  }
}
