import type { Metadata, Viewport } from 'next'
import { Inter } from 'next/font/google'
import { NextIntlClientProvider } from 'next-intl'
import { getMessages, setRequestLocale } from 'next-intl/server'
import { notFound } from 'next/navigation'
import { routing } from '../../i18n.config'
import { Providers } from '../providers'
import Header from '../../components/layout/Header'
import Footer from '../../components/layout/Footer'
import { MainWidthContainer } from '../../components/layout/MainWidthContainer'
import ErrorBoundary from '../../components/ErrorBoundary'
import { getDeviceFromHeaders } from '@/shared/device/resolveDevice'
import { getIsNativeAppShellFromHeaders } from '@/shared/device/resolveAppShell'
import { MobileShell } from '@/mobile/layouts/MobileShell'
import { HtmlLangSync } from '@/shared/i18n/HtmlLangSync'

const inter = Inter({
  subsets: ['latin'],
  variable: '--font-inter',
  display: 'swap',
  preload: true,
})

export const metadata: Metadata = {
  title: 'GLOBAL AUDITION',
  description: 'Online audition platform connecting agencies and applicants',
}

export const viewport: Viewport = {
  width: 'device-width',
  initialScale: 1,
}

export function generateStaticParams() {
  return routing.locales.map((locale) => ({ locale }))
}

export default async function LocaleLayout({
  children,
  params,
}: {
  children: React.ReactNode
  params: Promise<{ locale: string }>
}) {
  const { locale } = await params

  if (!routing.locales.includes(locale as any)) {
    notFound()
  }

  setRequestLocale(locale)

  const messages = await getMessages()
  const device = getDeviceFromHeaders()
  // 네이티브 앱 WebView 안에서는 앱 헤더(뒤로·제목·언어)가 이미 있으므로 사이트 헤더를 그리지 않는다(헤더 한 줄).
  const inNativeApp = getIsNativeAppShellFromHeaders()

  const body = (
    <main className={inNativeApp ? 'flex-1' : 'flex-1 pt-14 lg:pt-16'}>
      <ErrorBoundary>
        <MainWidthContainer>{children}</MainWidthContainer>
      </ErrorBoundary>
    </main>
  )

  return (
    <NextIntlClientProvider locale={locale} messages={messages}>
      <HtmlLangSync />
      <div className={`flex flex-col min-h-screen ${inter.variable}`}>
        {inNativeApp ? null : <Header />}
        {device === 'mobile' ? <MobileShell>{body}</MobileShell> : (
          <>
            {body}
            <Footer />
          </>
        )}
      </div>
    </NextIntlClientProvider>
  )
}
