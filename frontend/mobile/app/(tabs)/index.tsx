import { type ReactNode } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useRouter } from 'expo-router'
import { FlatList, Pressable, StyleSheet, Text, View, useWindowDimensions } from 'react-native'
import { useTranslation } from 'react-i18next'
import { auditionApi, auditionRecommendationsApi, publicPlatformApi } from '../../src/api/endpoints'
import { queryKeys } from '../../src/api/queryKeys'
import type { AuditionDto } from '../../src/api/types'
import type { PublicChannelRow } from '../../src/domain/channelCard'
import { useAudienceCountry } from '../../src/domain/AudienceCountryProvider'
import { HomeChannelCard } from '../../src/features/home/HomeChannelCard'
import { HOME_CAROUSEL_LIMIT, carouselCardWidth, pickHomeAuditions } from '../../src/features/home/homeCarousel'
import { scriptLineHeight } from '../../src/i18n/typography'
import { AudienceFilter } from '../../src/ui/AudienceFilter'
import { AuditionCard } from '../../src/ui/AuditionCard'
import { EmptyState, ErrorState } from '../../src/ui/EmptyState'
import { Screen } from '../../src/ui/Screen'
import { colors, space } from '../../src/theme/tokens'
import { publicChannelQueryOptions } from '../../../web/src/shared/channel/publicChannelCache'

const CARD_GAP = 12

/**
 * 홈: 마감 임박(없으면 최신) 오디션 캐러셀과 그 아래 채널 캐러셀.
 * 가로로 한 장씩 스냅되어 넘어가며, 전체 목록은 각 섹션의 '전체 보기'로 연다.
 */
export default function HomeScreen() {
  const { t, i18n } = useTranslation()
  const router = useRouter()
  const { country } = useAudienceCountry()
  const { width } = useWindowDimensions()
  const contentWidth = width - space.lg * 2

  const closingSoon = useQuery({
    queryKey: queryKeys.closingSoon(country, HOME_CAROUSEL_LIMIT),
    queryFn: () => auditionRecommendationsApi.closingSoon(country, HOME_CAROUSEL_LIMIT),
  })
  const latest = useQuery({
    queryKey: [...queryKeys.auditionsOpen(country, i18n.language), 'home-latest'],
    queryFn: () => auditionApi.listOpen(country),
  })
  const channels = useQuery({
    queryKey: ['home-channels', country, HOME_CAROUSEL_LIMIT],
    ...publicChannelQueryOptions,
    queryFn: async () => {
      const data = await publicPlatformApi.channels({
        country: country === 'ALL' ? undefined : country,
        sort: 'RECENT_ACTIVITY',
        limit: String(HOME_CAROUSEL_LIMIT),
        offset: '0',
      })
      return Array.isArray(data) ? (data as PublicChannelRow[]) : []
    },
  })

  const pick = pickHomeAuditions<AuditionDto>(closingSoon.data, latest.data)
  const auditionsPending = closingSoon.isPending || (pick.kind === 'latest' && latest.isPending)
  const auditionsFailed = closingSoon.isError && latest.isError
  const channelRows = (channels.data ?? []).filter((row) => row.userId).slice(0, HOME_CAROUSEL_LIMIT)

  return (
    <Screen
      topInset={false}
      refreshing={closingSoon.isRefetching || latest.isRefetching || channels.isRefetching}
      onRefresh={() => {
        void closingSoon.refetch()
        void latest.refetch()
        void channels.refetch()
      }}
    >
      <AudienceFilter />

      <Section
        title={pick.kind === 'closingSoon' ? t('recommend.closingSoonTitle') : t('recommend.latestTitle')}
        onSeeAll={() => router.push('/auditions')}
        seeAllLabel={t('home.seeAll')}
      >
        {auditionsFailed ? (
          <ErrorState message={t('errors.generic')} onRetry={() => { void closingSoon.refetch(); void latest.refetch() }} />
        ) : null}
        {!auditionsFailed && !auditionsPending && pick.items.length === 0 ? <EmptyState title={t('auditions.empty')} /> : null}
        {pick.items.length > 0 ? (
          <Carousel
            testID="home-audition-carousel"
            data={pick.items}
            contentWidth={contentWidth}
            keyOf={(row) => row.id}
            render={(audition) => (
              <AuditionCard audition={audition} variant="home" onPress={() => router.push(`/auditions/${audition.id}`)} />
            )}
          />
        ) : null}
      </Section>

      {/* 오디션 섹션과 같은 규칙: 로딩 중엔 비우고, 공개 채널이 없으면 짧은 빈 상태를 보여 준다. */}
      <Section title={t('recommend.channelsTitle')} onSeeAll={() => router.push('/(tabs)/channels')} seeAllLabel={t('home.seeAll')}>
        {!channels.isPending && channelRows.length === 0 ? (
          <EmptyState title={t('channel.listEmpty')} />
        ) : null}
        {channelRows.length > 0 ? (
          <Carousel
            testID="home-channel-carousel"
            data={channelRows}
            contentWidth={contentWidth}
            keyOf={(row) => String(row.userId)}
            render={(row) => <HomeChannelCard row={row} onOpen={() => router.push(`/channel/${row.userId}`)} />}
          />
        ) : null}
      </Section>
    </Screen>
  )
}

function Carousel<T>({
  data,
  contentWidth,
  keyOf,
  render,
  testID,
}: {
  data: T[]
  contentWidth: number
  keyOf: (row: T) => string
  render: (row: T) => ReactNode
  testID?: string
}) {
  // 1장이면 꽉 채우고, 여러 장이면 다음 카드가 오른쪽에 보이게(빈 공간 없음).
  const cardWidth = carouselCardWidth(contentWidth, data.length, CARD_GAP)
  return (
    <FlatList
      testID={testID}
      horizontal
      data={data}
      keyExtractor={keyOf}
      renderItem={({ item }) => <View style={{ width: cardWidth }}>{render(item)}</View>}
      ItemSeparatorComponent={() => <View style={{ width: CARD_GAP }} />}
      showsHorizontalScrollIndicator={false}
      snapToInterval={cardWidth + CARD_GAP}
      snapToAlignment="start"
      decelerationRate="fast"
      disableIntervalMomentum
      nestedScrollEnabled
    />
  )
}

function Section({
  title,
  seeAllLabel,
  onSeeAll,
  children,
}: {
  title: string
  seeAllLabel: string
  onSeeAll: () => void
  children: ReactNode
}) {
  const { i18n } = useTranslation()
  return (
    <View style={styles.section}>
      <View style={styles.sectionHead}>
        <Text style={[styles.sectionTitle, { lineHeight: scriptLineHeight(i18n.language, 18, 24) }]}>{title}</Text>
        <Pressable onPress={onSeeAll} accessibilityRole="link" accessibilityLabel={seeAllLabel}>
          <Text style={styles.seeAll}>{seeAllLabel}</Text>
        </Pressable>
      </View>
      <View style={styles.sectionBody}>{children}</View>
    </View>
  )
}

const styles = StyleSheet.create({
  section: { marginTop: 8, marginBottom: 16, gap: 10 },
  sectionHead: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  sectionTitle: { flex: 1, fontSize: 18, fontWeight: '700', color: colors.text },
  seeAll: { fontSize: 13, fontWeight: '600', color: colors.purple },
  sectionBody: { gap: 12 },
})
