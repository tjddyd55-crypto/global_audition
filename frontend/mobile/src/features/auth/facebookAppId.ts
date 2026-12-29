/**
 * Expo Facebook 훅은 앱 ID가 없으면 즉시 throw 한다.
 * Metro 는 `process.env.EXPO_PUBLIC_*` 정적 접근만 빌드에 인라인한다.
 * process.env 별칭이나 동적 키 조회는 Metro 인라인을 깨므로 쓰지 않는다.
 */
export function readFacebookAppId(overrideAppId?: string): string {
  const raw = overrideAppId === undefined
    ? process.env.EXPO_PUBLIC_FACEBOOK_APP_ID
    : overrideAppId
  return raw?.trim() ?? ''
}

export function facebookSignInConfigured(overrideAppId?: string): boolean {
  return Boolean(readFacebookAppId(overrideAppId))
}
