import { Platform } from 'react-native'
import { apiRequest } from '../../api/http'
import { getAccessToken } from '../../auth/secureSession'

export type IapCatalogItem = {
  packageId: string
  packageName: string
  credits: number
  bonusCredits: number
  usdPrice: number
  storeProductId: string
  channel: string
  featured?: boolean
  description?: string | null
}

export type IapRuntime = {
  testCheckoutAllowed: boolean
  liveCheckoutAllowed: boolean
  googleConfigured: boolean
  appleConfigured: boolean
  /** Present on servers that report per-channel checkout availability. */
  appleSandboxCheckoutAllowed?: boolean
  googlePlayCheckoutAllowed?: boolean
  googlePlayTestCheckoutAllowed?: boolean
  appleCheckoutAllowed?: boolean
}

export type IapOrder = {
  orderNo: string
  status: string
  packageId: string
  storeProductId: string
  appAccountToken: string
  credits: number
  bonusCredits: number
  environment: 'TEST' | 'LIVE' | string
}

export function iapChannel(): 'GOOGLE_PLAY' | 'APPLE_IAP' {
  return Platform.OS === 'ios' ? 'APPLE_IAP' : 'GOOGLE_PLAY'
}

export const iapApi = {
  runtime: async () => {
    const token = await getAccessToken()
    if (token) {
      try {
        return await apiRequest<IapRuntime>('/iap/runtime')
      } catch (error) {
        console.warn('[iap] signed-in runtime unavailable', error instanceof Error ? error.message : error)
      }
    }
    return apiRequest<IapRuntime>('/iap/public/runtime', { auth: false })
  },
  catalog: async (channel: string): Promise<IapCatalogItem[]> => {
    const rows = await apiRequest<IapCatalogItem[]>('/iap/catalog', { query: { channel } })
    return rows ?? []
  },
  createOrder: (packageId: string, channel: string) =>
    apiRequest<IapOrder>('/iap/orders', { method: 'POST', body: { packageId, channel } }),
  verify: (body: {
    orderNo: string
    channel: string
    storeProductId: string
    purchaseToken?: string
    signedTransaction?: string
  }) => apiRequest<{ status: string; balance?: number; receiptId?: string }>('/iap/verify', { method: 'POST', body }),
  consumeAck: (receiptId: string, success: boolean) =>
    apiRequest('/iap/consume-ack', { method: 'POST', body: { receiptId, success } }),
}