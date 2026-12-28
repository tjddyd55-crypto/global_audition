import Constants from 'expo-constants'
import { randomUUID } from 'expo-crypto'
import * as Notifications from 'expo-notifications'
import * as SecureStore from 'expo-secure-store'
import { Platform } from 'react-native'
import { apiRequest } from '../../api/http'
import { getRuntimeLocale } from '../../i18n/runtime'

const INSTALLATION = 'ios.push.installation'
const ENABLED_ACCOUNT = 'ios.push.enabledAccount'
export const iosPushAvailable = Platform.OS === 'ios'
let operations: Promise<unknown> = Promise.resolve()

function serialize<T>(operation: () => Promise<T>): Promise<T> {
  const result = operations.then(operation, operation)
  operations = result.catch(() => undefined)
  return result
}

export async function iosPushEnabledFor(userId: string): Promise<boolean> {
  if (!iosPushAvailable) return false
  return (await SecureStore.getItemAsync(ENABLED_ACCOUNT)) === userId
    && (await Notifications.getPermissionsAsync()).granted
}

async function deviceToken(): Promise<string> {
  const token = await Notifications.getDevicePushTokenAsync()
  if (token.type !== 'ios' || typeof token.data !== 'string') {
    throw new Error('IOS_PUSH_TOKEN_UNAVAILABLE')
  }
  return token.data
}

async function attach(): Promise<void> {
  let installation = await SecureStore.getItemAsync(INSTALLATION)
  if (!installation) {
    installation = randomUUID()
    await SecureStore.setItemAsync(INSTALLATION, installation)
  }
  await apiRequest(`/me/ios-push/installations/${installation}`, {
    method: 'PUT',
    body: { token: await deviceToken(), locale: getRuntimeLocale() },
  })
}

export function enableIosPush(userId: string): Promise<boolean> {
  return serialize(async () => {
    if (!iosPushAvailable) return false
    let permission = await Notifications.getPermissionsAsync()
    if (!permission.granted && permission.canAskAgain) {
      permission = await Notifications.requestPermissionsAsync()
    }
    if (!permission.granted) return false
    await attach()
    await SecureStore.setItemAsync(ENABLED_ACCOUNT, userId)
    return true
  })
}

export function refreshIosPush(userId: string): Promise<void> {
  return serialize(async () => {
    if (!iosPushAvailable || (await SecureStore.getItemAsync(ENABLED_ACCOUNT)) !== userId) return
    if ((await Notifications.getPermissionsAsync()).granted) await attach()
    else await detach()
  })
}

async function detach() {
  const installation = await SecureStore.getItemAsync(INSTALLATION)
  if (installation) await apiRequest(`/me/ios-push/installations/${installation}`, { method: 'DELETE' })
}

export function disableIosPush(): Promise<void> {
  return serialize(async () => {
    if (!iosPushAvailable) return
    try {
      await detach()
    } finally {
      await SecureStore.deleteItemAsync(ENABLED_ACCOUNT)
    }
  })
}

export function iosPushProjectConfigured(): boolean {
  return Boolean(Constants.expoConfig?.extra?.eas?.projectId)
}
