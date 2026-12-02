import * as SecureStore from 'expo-secure-store'
import type { IapChannelName } from './iapCheckoutNotice'

const KEY = 'iap.pendingOrder.v1'

export type PendingIapOrder = {
  orderNo: string
  packageId: string
  channel: IapChannelName
  storeProductId: string
  environment: 'TEST' | 'LIVE'
  savedAt: string
}

export async function savePendingIapOrder(order: PendingIapOrder): Promise<void> {
  await SecureStore.setItemAsync(KEY, JSON.stringify(order))
}

export async function loadPendingIapOrder(): Promise<PendingIapOrder | null> {
  const raw = await SecureStore.getItemAsync(KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as PendingIapOrder
  } catch {
    return null
  }
}

export async function clearPendingIapOrder(): Promise<void> {
  await SecureStore.deleteItemAsync(KEY)
}