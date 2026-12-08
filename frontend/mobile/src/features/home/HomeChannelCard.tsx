import type { PublicChannelRow } from '../../domain/channelCard'
import { ChannelVideoCard } from '../../ui/ChannelVideoCard'

/** 홈 추천 인재 채널 카드: 채널 목록과 같은 유튜브식 카드. */
export function HomeChannelCard({ row, onOpen }: { row: PublicChannelRow; onOpen: () => void }) {
  return <ChannelVideoCard row={row} onOpen={onOpen} testID="home-channel-card" />
}
