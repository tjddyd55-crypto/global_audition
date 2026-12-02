// 루트 레이아웃 - Next.js App Router 필수 구조
// next-intl 미들웨어가 자동으로 /를 /ko로 리다이렉트합니다
// 동시에 미들웨어가 주입한 x-device 헤더를 읽어 DeviceProvider에 전달합니다.
import './globals.css'
import type { Metadata, Viewport } from 'next'
import { Providers } from './providers'
import { DeviceProvider } from '@/shared/device/DeviceContext'
import { getDeviceFromHeaders } from '@/shared/device/resolveDevice'
import { getLocale } from 'next-intl/server'

/**
 * PWA 메타데이터.
 * 루트 레이아웃에서 정적으로 내보내면 모든 하위 라우트가 상속받는다.
 */
export const metadata: Metadata = {
  applicationName: 'GLOBAL AUDITION',
  title: { default: 'GLOBAL AUDITION', template: '%s · GLOBAL AUDITION' },
  manifest: '/manifest.webmanifest',
  appleWebApp: {
    capable: true,
    statusBarStyle: 'black-translucent',
    title: 'GLOBAL AUDITION',
  },
  // Chrome/Android 권장: apple-mobile-web-app-capable(Next.js가 자동 주입)과 함께
  // 표준화된 mobile-web-app-capable도 선언해 DevTools의 deprecation 경고를 없앤다.
  other: {
    'mobile-web-app-capable': 'yes',
  },
  // 아이콘은 `src/app/icon.png`·`src/app/apple-icon.png`(브랜드 자산)으로 Next가 자동 주입한다.
  icons: {
    icon: [{ url: '/icons/icon-192.png', sizes: '192x192', type: 'image/png' }],
    apple: [{ url: '/icons/apple-touch-icon.png', sizes: '180x180', type: 'image/png' }],
  },
}

export const viewport: Viewport = {
  themeColor: '#2A1B6E',
  width: 'device-width',
  initialScale: 1,
  viewportFit: 'cover',
}

export default async function RootLayout({
  children,
}: {
  children: React.ReactNode
}) {
  // Next.js App Router에서는 루트 레이아웃이 <html>과 <body>를 반환해야 합니다
  // [locale]/layout.tsx는 내용만 제공합니다
  const device = getDeviceFromHeaders()
  let locale = 'ko'
  try {
    locale = await getLocale()
  } catch {
    locale = 'ko'
  }
  return (
    <html suppressHydrationWarning lang={locale} data-device={device}>
      <body suppressHydrationWarning>
        <DeviceProvider value={device}>
          <Providers>{children}</Providers>
        </DeviceProvider>
      </body>
    </html>
  )
}
