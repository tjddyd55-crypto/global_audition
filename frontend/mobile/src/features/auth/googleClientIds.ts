export type GoogleClientIds = { web: string; ios: string; android: string }

export function readGoogleClientIds(
  env: Record<string, string | undefined> = process.env,
): GoogleClientIds {
  return {
    web: env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID?.trim() ?? '',
    ios: env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID?.trim() ?? '',
    android: env.EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID?.trim() ?? '',
  }
}

/** Expo Google 훅은 현재 플랫폼 전용 클라이언트 ID가 없으면 즉시 throw 한다. */
export function googleClientIdForPlatform(os: string, ids: GoogleClientIds = readGoogleClientIds()): string {
  if (os === 'ios') return ids.ios
  if (os === 'android') return ids.android
  return ids.web
}

export function googleSignInConfigured(
  os: string,
  ids: GoogleClientIds = readGoogleClientIds(),
): boolean {
  return Boolean(googleClientIdForPlatform(os, ids))
}
