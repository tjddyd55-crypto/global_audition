'use client'

import type { PublicChannelListItem } from '@/shared/api/channel'
import { ChannelVideoCard } from '@/components/channel/ChannelVideoCard'

/** 홈 추천 인재 채널 카드(목록과 같은 유튜브식 카드). */
export function HomeChannelCard({ channel }: { channel: PublicChannelListItem }) {
  return <ChannelVideoCard channel={channel} testId="home-channel-card" />
}
