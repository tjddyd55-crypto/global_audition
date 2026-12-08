'use client'

import { useState } from 'react'
import { useLocale, useTranslations } from 'next-intl'
import { Link } from '@/i18n.config'
import type { PublicChannelListItem } from '@/shared/api/channel'
import { formatCount } from '@/shared/money/currency'

/**
 * 유튜브식 채널 카드: 위 16:9 대표 영상 썸네일(없으면 '대표 영상이 없습니다'),
 * 아래 아바타(또는 이니셜)·활동명·팔로워/영상 수·한 줄 소개. 카드 전체가 채널 링크.
 */
export function ChannelVideoCard({ channel, testId = 'channel-card' }: { channel: PublicChannelListItem; testId?: string }) {
  const t = useTranslations('channel')
  const locale = useLocale()
  const [thumbFailed, setThumbFailed] = useState(false)
  const [avatarFailed, setAvatarFailed] = useState(false)
  const name = (typeof channel.nickname === 'string' && channel.nickname.trim()) || t('nameFallback')
  const intro = (channel.shortBio ?? '').trim() || (typeof channel.introText === 'string' ? channel.introText.trim() : '')
  const thumb = channel.featuredThumbnailUrl?.trim()
  const avatar = channel.profileImage?.trim()
  const initial = Array.from(name)[0]?.toUpperCase() ?? '?'
  return (
    <Link
      href={`/channel/${channel.userId}`}
      data-testid={testId}
      aria-label={name}
      className="group flex h-full min-w-0 flex-col overflow-hidden rounded-2xl border border-neutral-200 bg-white text-inherit no-underline transition hover:shadow-md"
    >
      <div className="relative aspect-video w-full overflow-hidden bg-neutral-100">
        {thumb && !thumbFailed ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={thumb} alt="" loading="lazy" onError={() => setThumbFailed(true)} className="h-full w-full object-cover" />
        ) : (
          <div data-testid="channel-card-no-video" className="flex h-full w-full flex-col items-center justify-center gap-1 bg-gradient-to-br from-neutral-100 to-violet-50 text-neutral-500">
            <span aria-hidden className="text-2xl">▶</span>
            <span className="text-sm font-medium">{t('noFeaturedVideo')}</span>
          </div>
        )}
      </div>
      <div className="flex min-w-0 gap-3 p-3">
        {avatar && !avatarFailed ? (
          // eslint-disable-next-line @next/next/no-img-element
          <img src={avatar} alt="" loading="lazy" onError={() => setAvatarFailed(true)} className="h-10 w-10 shrink-0 rounded-full bg-neutral-100 object-cover" />
        ) : (
          <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-violet-50 font-extrabold text-violet-700">{initial}</span>
        )}
        <div className="min-w-0 flex-1">
          <h3 className="truncate text-[15px] font-bold leading-snug text-neutral-900">{name}</h3>
          <p className="mt-0.5 truncate text-xs text-neutral-500">
            {t('cardStats', {
              followers: formatCount(Number(channel.subscriberCount ?? 0), locale),
              videos: formatCount(Number(channel.videoCount ?? 0), locale),
            })}
          </p>
          <p className="mt-0.5 line-clamp-1 break-words text-xs text-neutral-600">{intro || t('descFallback')}</p>
        </div>
      </div>
    </Link>
  )
}
