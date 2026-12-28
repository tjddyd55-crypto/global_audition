import * as AppleAuthentication from 'expo-apple-authentication'
import * as Crypto from 'expo-crypto'
import { Platform } from 'react-native'
import { apiRequest } from '../../api/http'
import type { AuthResponse } from '../../api/types'

export type SocialProvider = 'GOOGLE' | 'APPLE'

export type SocialLoginResult =
  | { status: 'AUTHENTICATED'; session: AuthResponse }
  | {
      status: 'SIGNUP_REQUIRED'
      signupTicket: string
      email: string | null
      name: string | null
      privateRelay: boolean
      provider: SocialProvider
    }

export type SocialSignupDraft = {
  signupTicket: string
  email: string
  name: string | null
  privateRelay: boolean
  provider: SocialProvider
}

let pendingDraft: SocialSignupDraft | null = null

export function saveSocialSignupDraft(draft: SocialSignupDraft) {
  pendingDraft = draft
}

export function readSocialSignupDraft(): SocialSignupDraft | null {
  return pendingDraft
}

export function clearSocialSignupDraft() {
  pendingDraft = null
}

export function googleClientIds() {
  return {
    web: process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID?.trim() ?? '',
    ios: process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID?.trim() ?? '',
    android: process.env.EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID?.trim() ?? '',
  }
}

export function googleSignInConfigured(): boolean {
  const ids = googleClientIds()
  if (Platform.OS === 'ios') return Boolean(ids.ios || ids.web)
  if (Platform.OS === 'android') return Boolean(ids.android || ids.web)
  return Boolean(ids.web)
}

export async function appleSignInAvailable(): Promise<boolean> {
  if (Platform.OS !== 'ios') return false
  return AppleAuthentication.isAvailableAsync()
}

export async function requestAppleIdentity(): Promise<{ idToken: string; nonce: string; fullName: string | null }> {
  const nonce = Crypto.randomUUID()
  const hashed = await Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, nonce)
  const credential = await AppleAuthentication.signInAsync({
    requestedScopes: [
      AppleAuthentication.AppleAuthenticationScope.FULL_NAME,
      AppleAuthentication.AppleAuthenticationScope.EMAIL,
    ],
    nonce: hashed,
  })
  if (!credential.identityToken) throw new Error('SOCIAL_TOKEN_MISSING')
  const fullName = [credential.fullName?.givenName, credential.fullName?.familyName].filter(Boolean).join(' ')
  return { idToken: credential.identityToken, nonce, fullName: fullName || null }
}

export async function socialLogin(body: {
  provider: SocialProvider
  idToken: string
  nonce?: string
  fullName?: string | null
}): Promise<SocialLoginResult> {
  return apiRequest<SocialLoginResult>('/auth/social/login', { method: 'POST', body, auth: false })
}

export async function socialSignup(signupTicket: string, profile: Record<string, unknown>): Promise<AuthResponse> {
  return apiRequest<AuthResponse>('/auth/social/signup', {
    method: 'POST',
    body: { signupTicket, profile },
    auth: false,
  })
}
