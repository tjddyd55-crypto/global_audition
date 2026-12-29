import type { Metadata } from 'next'
import { getTranslations } from 'next-intl/server'
import { getDeviceFromHeaders } from '@/shared/device/resolveDevice'
import { fetchPublicJson, requestOrigin, shareMetadata } from '@/shared/seo/publicMetadata'
import PcAuditionDetailPage from '@/pc/pages/auditions/DetailPage'
import MobileAuditionDetailPage from '@/mobile/pages/auditions/DetailPage'

type PageProps = {
  params: { locale: string; id: string } | Promise<{ locale: string; id: string }>
}

export async function generateMetadata({ params }: PageProps): Promise<Metadata> {
  const { locale, id } = await params
  const t = await getTranslations({ locale, namespace: 'share' })
  const origin = requestOrigin()
  const data = await fetchPublicJson(`/api/auditions/${encodeURIComponent(id)}?locale=${encodeURIComponent(locale)}`, origin)
  const title = String(data?.title ?? t('auditionFallbackTitle'))
  const description = String(data?.description ?? t('auditionFallbackDescription')).slice(0, 180)
  const image = typeof data?.posterUrl === 'string' ? data.posterUrl : typeof data?.imageUrl === 'string' ? data.imageUrl : null
  return shareMetadata({
    locale,
    title,
    description,
    path: `/${locale}/auditions/${id}`,
    image,
    origin,
  })
}

export default function AuditionDetailRoute() {
  return getDeviceFromHeaders() === 'mobile' ? <MobileAuditionDetailPage /> : <PcAuditionDetailPage />
}
