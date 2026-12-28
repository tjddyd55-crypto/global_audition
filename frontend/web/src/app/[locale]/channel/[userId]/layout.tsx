import type { Metadata } from 'next'
import { getTranslations } from 'next-intl/server'
import { fetchPublicJson, requestOrigin, shareMetadata } from '@/shared/seo/publicMetadata'

type LayoutProps = {
  children: React.ReactNode
  params: { locale: string; userId: string } | Promise<{ locale: string; userId: string }>
}

export async function generateMetadata({ params }: LayoutProps): Promise<Metadata> {
  const { locale, userId } = await params
  const t = await getTranslations({ locale, namespace: 'share' })
  const origin = requestOrigin()
  const data = await fetchPublicJson(`/api/channels/${encodeURIComponent(userId)}?locale=${encodeURIComponent(locale)}`, origin)
  const name = String(data?.nickname ?? data?.displayName ?? t('channelFallbackTitle'))
  const description = String(data?.shortBio ?? data?.description ?? t('channelFallbackDescription')).slice(0, 180)
  const image = typeof data?.profileImageUrl === 'string' ? data.profileImageUrl : null
  return shareMetadata({
    locale,
    title: name,
    description,
    path: `/${locale}/channel/${userId}`,
    image,
    origin,
  })
}

export default function ChannelLayout({ children }: LayoutProps) {
  return children
}
