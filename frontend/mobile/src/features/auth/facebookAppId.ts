/** Expo Facebook 훅은 앱 ID가 없으면 즉시 throw 한다. */
export function readFacebookAppId(
  env: Record<string, string | undefined> = process.env,
): string {
  return env.EXPO_PUBLIC_FACEBOOK_APP_ID?.trim() ?? ''
}

export function facebookSignInConfigured(
  env: Record<string, string | undefined> = process.env,
): boolean {
  return Boolean(readFacebookAppId(env))
}
