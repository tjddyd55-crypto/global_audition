import type { ExpoConfig, ConfigContext } from 'expo/config'
import locales from '../web/messages/locales.json'

/**
 * 이 앱의 역할
 * - applicant-first 네이티브 클라이언트 (Expo Router).
 * - 기존 Spring API/DTO/상태머신을 SSOT로 호출한다. 도메인을 다시 만들지 않는다.
 * - 복잡한 오디션 생성은 웹 폴백(WebView)으로 연다. PC/웹은 삭제하지 않는다.
 *
 * 환경변수
 * - EXPO_PUBLIC_WEB_URL: 웹 폴백 URL + API 프록시 기본 origin.
 * - EXPO_PUBLIC_API_URL: 직접 백엔드 `/api` origin. 비우면 `${WEB_URL}/api`.
 * - EXPO_PUBLIC_ALLOWED_HOSTS: WebView 내부 호스트 목록.
 * - EAS_BUILD_PROFILE: EAS 빌드 프로필 이름.
 */
/** Railway 임시 호스트. 운영 도메인 확정 후 EAS production `EXPO_PUBLIC_WEB_URL`로 덮어쓴다. */
const FALLBACK_WEB_URL = 'https://frontend-production-8613a.up.railway.app'

/**
 * EAS 프로필별 기본 웹 origin (eas.json build.*.env 와 같은 값).
 * `eas update`는 eas.json 의 build profile env 를 읽지 않는다. 그래서 EXPO_PUBLIC_* 없이
 * `EAS_BUILD_PROFILE=preview eas update` 로 발행하면 Production 주소가 OTA manifest 에 박혀
 * preview(Development) 앱의 모든 API 호출이 실패했다. 프로필 이름만으로도 올바른 Dev 주소를 쓰게 한다.
 */
export const PROFILE_WEB_URLS: Readonly<Record<string, string>> = {
  preview: 'https://frontend-develop-3d3e.up.railway.app',
  production: FALLBACK_WEB_URL,
}

export function resolveWebUrl(env: Record<string, string | undefined>): string {
  const explicit = env.EXPO_PUBLIC_WEB_URL?.trim()
  if (explicit) return explicit
  const profile = env.EAS_BUILD_PROFILE?.trim()
  return (profile && PROFILE_WEB_URLS[profile]) || FALLBACK_WEB_URL
}

export default ({ config }: ConfigContext): ExpoConfig => {
  const webUrl = resolveWebUrl(process.env)
  const apiUrl = process.env.EXPO_PUBLIC_API_URL?.trim() || `${webUrl.replace(/\/+$/, '')}/api`
  const allowedHosts = parseHosts(process.env.EXPO_PUBLIC_ALLOWED_HOSTS, webUrl)
  const profile = process.env.EAS_BUILD_PROFILE?.trim() ?? 'local'
  const developmentLinks = profile === 'preview' && webUrl === PROFILE_WEB_URLS.preview
  const productionProfile = profile === 'production' || profile === 'production-apk'
  const googleServicesFile =
    (developmentLinks || productionProfile) ? process.env.GOOGLE_SERVICES_JSON?.trim() : undefined
  const appLinkHost = process.env.EXPO_PUBLIC_APP_LINK_HOST?.trim().toLowerCase()
  const appLinkAutoVerify = process.env.EXPO_PUBLIC_APP_LINK_AUTO_VERIFY === 'true'
  const facebookAppId = process.env.EXPO_PUBLIC_FACEBOOK_APP_ID?.trim() || ''
  const iosAssociatedDomains = parseAssociatedDomains(
    process.env.IOS_ASSOCIATED_DOMAINS,
    appLinkHost,
    developmentLinks ? new URL(PROFILE_WEB_URLS.preview).hostname : undefined,
  )
  const uuidPattern = '........-....-....-....-............'
  const publicPaths = [...locales.publicSelector, 'zh'].flatMap(locale => [
    `/${locale}/auditions/${uuidPattern}`,
    `/${locale}/auditions/${uuidPattern}/vote`,
    `/${locale}/channel/${uuidPattern}`,
    `/${locale}/register`,
  ])

  return {
    ...config,
    name: 'GLOBAL AUDITION',
    slug: 'global-audition',
    scheme: facebookAppId ? ['globalaudition', `fb${facebookAppId}`] : 'globalaudition',
    version: developmentLinks ? '1.2.0' : '1.0.0',
    orientation: 'portrait',
    icon: './assets/icon.png',
    userInterfaceStyle: 'light',
    newArchEnabled: true,
    splash: {
      image: './assets/splash-icon.png',
      resizeMode: 'contain',
      backgroundColor: '#0F1648',
    },
    assetBundlePatterns: ['**/*'],
    ios: {
      supportsTablet: false,
      bundleIdentifier: 'com.globalaudition.app',
      usesAppleSignIn: true,
      ...(iosAssociatedDomains.length > 0 ? { associatedDomains: iosAssociatedDomains } : {}),
      infoPlist: {
        CFBundleAllowMixedLocalizations: true,
        NSPhotoLibraryUsageDescription:
          '갤러리에서 오디션 지원 영상을 선택하기 위해 사진 라이브러리에 접근합니다.',
        ITSAppUsesNonExemptEncryption: false,
        UIBackgroundModes: ['remote-notification'],
      },
    },
    android: {
      package: 'com.globalaudition.app',
      ...(googleServicesFile ? { googleServicesFile } : {}),
      adaptiveIcon: {
        foregroundImage: './assets/adaptive-icon.png',
        backgroundColor: '#3F4FD0',
      },
      edgeToEdgeEnabled: true,
      predictiveBackGestureEnabled: false,
      permissions: [
        'android.permission.INTERNET',
        'android.permission.ACCESS_NETWORK_STATE',
      ],
      // The app only uses the system Photo Picker (expo-image-picker, Android 13+).
      // Broad photo/video/storage access is not needed and is flagged by Play policy.
      blockedPermissions: [
        'android.permission.READ_MEDIA_IMAGES',
        'android.permission.READ_MEDIA_VIDEO',
        'android.permission.READ_EXTERNAL_STORAGE',
        'android.permission.WRITE_EXTERNAL_STORAGE',
        'android.permission.CAMERA',
        'android.permission.RECORD_AUDIO',
      ],
      intentFilters: [
        ...(developmentLinks ? [{
          action: 'VIEW',
          autoVerify: true,
          data: publicPaths.map(pathPattern => ({
            scheme: 'https', host: new URL(PROFILE_WEB_URLS.preview).hostname, pathPattern,
          })),
          category: ['BROWSABLE', 'DEFAULT'],
        }] : []),
        ...(productionProfile && appLinkHost ? [{
          action: 'VIEW',
          autoVerify: appLinkAutoVerify,
          data: publicPaths.map(pathPattern => ({
            scheme: 'https', host: appLinkHost, pathPattern,
          })),
          category: ['BROWSABLE', 'DEFAULT'],
        }] : []),
        {
          action: 'VIEW',
          autoVerify: false,
          data: [{ scheme: 'globalaudition', host: 'payments', pathPrefix: '/success' }],
          category: ['BROWSABLE', 'DEFAULT'],
        },
        {
          action: 'VIEW',
          autoVerify: false,
          data: [{ scheme: 'globalaudition', host: 'payments', pathPrefix: '/fail' }],
          category: ['BROWSABLE', 'DEFAULT'],
        },
      ],
    },
    web: {
      favicon: './assets/favicon.png',
    },
    // EAS Update(OTA) 구성
    // - url: EAS가 제공하는 이 프로젝트 전용 업데이트 엔드포인트.
    // - checkAutomatically='ON_LOAD': 앱이 켜질 때마다 네이티브 단에서 자동 체크한다.
    //   발견된 업데이트는 백그라운드에서 다운로드되고, '다음 부팅'에 자동 적용된다.
    //   사용자가 업데이트를 느끼지 않게 하려는 의도적 설계이다.
    // - fallbackToCacheTimeout=0: 시작 시 원격 체크로 앱 기동을 지연시키지 않는다.
    //   느린 네트워크/오프라인에서도 즉시 기존 번들로 시작한다.
    // - runtimeVersion.policy='appVersion': 네이티브 버전(1.0.0)이 바뀌면
    //   OTA 호환이 끊긴다. WebView 쉘 앱에서 가장 안전한 기본값이다.
    //   (네이티브 모듈이 바뀌지 않는 한 쉘 JS는 OTA로 밀어넣을 수 있음)
    updates: {
      url: 'https://u.expo.dev/8cde4c16-2ac2-4014-990a-a59048d77496',
      checkAutomatically: 'ON_LOAD',
      fallbackToCacheTimeout: 0,
    },
    runtimeVersion: {
      policy: 'appVersion',
    },
    plugins: [
      'expo-router',
      'expo-secure-store',
      'expo-localization',
      'expo-iap',
      'expo-apple-authentication',
      'expo-web-browser',
      ['expo-notifications', { defaultChannel: 'activity' }],
      ...(developmentLinks ? ['./plugins/withAndroidPendingIntent'] : []),
      [
        'expo-image-picker',
        {
          photosPermission: '오디션 지원 참고 영상·프로필 이미지를 선택하기 위해 사진 라이브러리에 접근합니다.',
          // No in-app capture/recording — do not merge CAMERA / RECORD_AUDIO into the manifest.
          cameraPermission: false,
          microphonePermission: false,
        },
      ],
    ],
    extra: {
      webUrl,
      apiUrl,
      allowedHosts,
      androidPushConfigured: Boolean(googleServicesFile),
      iosPushConfigured: true,
      googleWebClientId: process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID?.trim() || null,
      googleIosClientId: process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID?.trim() || null,
      googleAndroidClientId: process.env.EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID?.trim() || null,
      facebookAppId: facebookAppId || null,
      buildProfile: profile,
      appLinkHost: appLinkHost ?? null,
      appLinkAutoVerify,
      // EAS 프로젝트 연결 식별자. `eas init` 결과를 동적 config(app.config.ts)에
      // 자동 주입할 수 없어 수동으로 박아둔다. 프로젝트를 다시 생성하거나
      // 전환할 때만 교체하면 된다(그 외 상황에서는 건드리지 말 것).
      eas: {
        projectId: '8cde4c16-2ac2-4014-990a-a59048d77496',
      },
    },
  }
}

function parseAssociatedDomains(
  raw: string | undefined,
  productionHost: string | undefined,
  previewHost: string | undefined,
): string[] {
  if (raw?.trim()) {
    return raw
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
      .map((entry) => (entry.startsWith('applinks:') ? entry : `applinks:${entry}`))
  }
  const hosts: string[] = []
  if (previewHost) hosts.push(`applinks:${previewHost}`)
  if (productionHost) hosts.push(`applinks:${productionHost}`)
  return hosts
}

function parseHosts(raw: string | undefined, fallbackUrl: string): string[] {
  if (raw && raw.trim().length > 0) {
    return raw
      .split(',')
      .map((s) => s.trim().toLowerCase())
      .filter(Boolean)
  }
  try {
    return [new URL(fallbackUrl).host.toLowerCase()]
  } catch {
    return []
  }
}
