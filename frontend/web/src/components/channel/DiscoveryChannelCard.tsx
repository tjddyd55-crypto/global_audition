'use client'

import type { PublicChannelListItem } from '@/shared/api/channel'
import { ChannelVideoCard } from '@/shared/channel/ChannelVideoCard'

/** PC 그리드 카드: 유튜브식(16:9 대표 영상 + 아바타·이름·팔로워/영상 수·한 줄 소개). */
export function DiscoveryChannelCard({ channel }: { channel: PublicChannelListItem }) {
  return <ChannelVideoCard channel={channel} testId="channel-card" />
}

/** 모바일 1열: 같은 카드를 전체 폭으로. */
export function DiscoveryChannelRow({ channel }: { channel: PublicChannelListItem }) {
  return <ChannelVideoCard channel={channel} testId="mobile-channel-card" />
}
