import { useAuth } from '../auth/AuthProvider'
import { useCardIntro } from '../i18n/usePublicFields'
import { useState } from 'react'
import { Image, Pressable, StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { channelCardView, type PublicChannelRow } from '../domain/channelCard'
import { formatCount } from '../i18n/format'
import { colors, radius } from '../theme/tokens'

/**
 * 유튜브식 채널 카드(홈 캐러셀·채널 목록 공용): 위 16:9 대표 영상 썸네일(없으면 '대표 영상이 없습니다'),
 * 아래 아바타(또는 이니셜)·활동명·팔로워/영상 수(쉼표)·한 줄 소개. 카드 전체를 누르면 채널로 이동.
 */
export function ChannelVideoCard({ row, onOpen, testID = 'channel-card' }: { row: PublicChannelRow; onOpen: () => void; testID?: string }) {
  const { t, i18n } = useTranslation()
  const [thumbFailed, setThumbFailed] = useState(false)
  const [avatarFailed, setAvatarFailed] = useState(false)
  const { session } = useAuth()
  const hasIntro = row.shortBio?.trim() || row.introText?.trim()
  const translation = useCardIntro(hasIntro ? row.userId : undefined, i18n.language, session?.userId)
  const card = channelCardView(row, { name: t('channel.nameFallback'), intro: t('channel.descFallback') }, translation)
  const showThumb = Boolean(card.thumbUri) && !thumbFailed
  const showAvatar = Boolean(card.avatarUri) && !avatarFailed
  return (
    <Pressable style={styles.card} onPress={onOpen} accessibilityRole="button" accessibilityLabel={card.name} testID={testID}>
      <View style={styles.media}>
        {showThumb ? (
          <Image source={{ uri: card.thumbUri ?? '' }} style={styles.thumb} resizeMode="cover" onError={() => setThumbFailed(true)} />
        ) : (
          <View style={styles.placeholder} testID="channel-card-no-video">
            <Text style={styles.placeholderIcon}>▶</Text>
            <Text style={styles.placeholderText}>{t('channel.noFeaturedVideo')}</Text>
          </View>
        )}
      </View>
      <View style={styles.body}>
        {showAvatar ? (
          <Image source={{ uri: card.avatarUri ?? '' }} style={styles.avatar} onError={() => setAvatarFailed(true)} />
        ) : (
          <View style={[styles.avatar, styles.avatarPlaceholder]}>
            <Text style={styles.avatarInitial}>{card.initial}</Text>
          </View>
        )}
        <View style={styles.text}>
          <Text style={styles.name} numberOfLines={1}>{card.name}</Text>
          <Text style={styles.meta} numberOfLines={1}>
            {t('channel.cardStats', { followers: formatCount(card.subscribers, i18n.language), videos: formatCount(card.videos, i18n.language) })}
          </Text>
          <Text style={[styles.intro, !card.hasIntro && styles.introHint]} numberOfLines={1}>{card.intro}</Text>
        </View>
      </View>
    </Pressable>
  )
}

const styles = StyleSheet.create({
  card: { backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border, borderRadius: radius.card, overflow: 'hidden' },
  media: { width: '100%', aspectRatio: 16 / 9, backgroundColor: '#f3f4f6' },
  thumb: { width: '100%', height: '100%' },
  placeholder: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 4, backgroundColor: colors.heroStart },
  placeholderIcon: { fontSize: 22, color: '#9ca3af' },
  placeholderText: { fontSize: 14, fontWeight: '600', color: '#6b7280' },
  body: { flexDirection: 'row', gap: 10, padding: 12, alignItems: 'flex-start' },
  avatar: { width: 40, height: 40, borderRadius: 20, backgroundColor: '#f1f1f4' },
  avatarPlaceholder: { alignItems: 'center', justifyContent: 'center', backgroundColor: colors.heroStart },
  avatarInitial: { fontSize: 16, fontWeight: '800', color: colors.purple },
  text: { flex: 1, minWidth: 0, gap: 2 },
  name: { fontSize: 15, fontWeight: '700', color: colors.text },
  meta: { fontSize: 12, color: colors.muted },
  intro: { fontSize: 12, color: '#4b5563' },
  introHint: { color: '#9ca3af' },
})
