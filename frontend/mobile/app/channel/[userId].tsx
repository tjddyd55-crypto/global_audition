import { useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocalSearchParams, useRouter } from 'expo-router'
import { useChannelFields } from '../../src/i18n/usePublicFields'
import { Platform, Image, Linking, Pressable, Share, StyleSheet, Text, View } from 'react-native'
import { useTranslation } from 'react-i18next'
import { publicPlatformApi } from '../../src/api/endpoints'
import { ApiError } from '../../src/api/http'
import type { ChannelCareerRow, MyChannelVideoItem } from '../../src/api/types'
import { useAuth } from '../../src/auth/AuthProvider'
import { WEB_URL } from '../../src/config/env'
import { NativeVideoPlayer } from '../../src/features/media/NativeVideoPlayer'
import { formatCount } from '../../src/i18n/format'
import { Button } from '../../src/ui/Button'
import { ChannelMetaLine } from '../../src/ui/ChannelMetaLine'
import { EmptyState } from '../../src/ui/EmptyState'
import { Screen } from '../../src/ui/Screen'
import { colors, radius } from '../../src/theme/tokens'
import { CAREER_CATEGORIES, formatCareerPeriod } from '../../../web/src/shared/channel/discovery'
import { toRecruitFieldCode } from '../../../web/src/shared/audition/recruitFields'
import { publicChannelQueryOptions } from '../../../web/src/shared/channel/publicChannelCache'
import { relativeAgo } from '../../../web/src/shared/time/relativeAgo'

type Tab = 'home' | 'videos' | 'about'

function thumbOf(v: MyChannelVideoItem): string | null {
  if (v.thumbnailUrl && /^https?:\/\//.test(v.thumbnailUrl)) return v.thumbnailUrl
  return v.youtubeVideoId ? `https://i.ytimg.com/vi/${v.youtubeVideoId}/hqdefault.jpg` : null
}

function isShorts(v: MyChannelVideoItem): boolean {
  return v.shorts === true || /\/shorts\//i.test(v.videoUrl ?? '')
}

export default function ChannelScreen() {
  const { t, i18n } = useTranslation()
  const router = useRouter()
  const queryClient = useQueryClient()
  const { session, isAuthenticated } = useAuth()
  const { userId } = useLocalSearchParams<{ userId: string }>()
  const id = String(userId ?? '')
  const [tab, setTab] = useState<Tab>('home')
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [playing, setPlaying] = useState(false)
  const [views, setViews] = useState<Record<string, number>>({})

  const query = useQuery({
    queryKey: Platform.OS === 'android' ? ['public-channel', id, isAuthenticated, i18n.language, session?.userId] : ['public-channel', id, isAuthenticated],
    ...publicChannelQueryOptions,
    queryFn: () => publicPlatformApi.channel(id),
    enabled: Boolean(id),
    retry: false,
  })
  const videosQuery = useQuery({
    queryKey: ['public-channel-videos', id],
    queryFn: () => publicPlatformApi.channelVideos(id),
    enabled: Boolean(id),
  })
  const follow = useMutation({
    mutationFn: () => (query.data?.subscribed ? publicPlatformApi.unfollow(id) : publicPlatformApi.follow(id)),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['public-channel', id] }),
  })

  const data = useChannelFields(query.data, i18n.language, tab === 'about', session?.userId)
  const featuredId = data?.featuredVideo?.videoId ?? data?.featuredVideoId ?? null
  const videos = useMemo(() => {
    const list = videosQuery.data ?? []
    const f = featuredId ? list.find((v) => v.videoId === featuredId) : undefined
    return f ? [f, ...list.filter((v) => v.videoId !== featuredId)] : list
  }, [videosQuery.data, featuredId])
  const selected = videos.find((v) => v.videoId === selectedId) ?? videos[0] ?? null

  if (query.isError) {
    const notFound = query.error instanceof ApiError && query.error.status === 404
    return (
      <Screen>
        <EmptyState title={notFound ? t('channel.privateNotice') : t('channel.loadFailed')} />
      </Screen>
    )
  }

  const own = Boolean(session?.userId && session.userId === id)
  const name = data?.nickname?.trim() || data?.displayName || ''
  const play = (v: MyChannelVideoItem) => {
    setSelectedId(v.videoId)
    setPlaying(true)
    if (v.embedStatus !== 'NOT_FOUND' && v.embedStatus !== 'RESTRICTED') {
      publicPlatformApi
        .bumpView(v.videoId)
        .then((r) => {
          const n = Number((r as { viewCount?: unknown } | null)?.viewCount)
          if (Number.isFinite(n)) setViews((cur) => ({ ...cur, [v.videoId]: n }))
        })
        .catch(() => undefined)
    }
  }
  const viewsOf = (v: MyChannelVideoItem) => views[v.videoId] ?? Number(v.viewCount ?? 0)

  const intro = data?.shortBio?.trim() || data?.channelDescription?.trim() || data?.introText?.trim() || ''
  const featured = featuredId ? videos.find((v) => v.videoId === featuredId) ?? videos[0] ?? null : videos[0] ?? null
  const current = selected && selectedId ? selected : featured
  const agoText = (v: MyChannelVideoItem) => {
    const a = relativeAgo(v.createdAt)
    return a ? t(`channel.ago.${a.unit}`, { n: a.n }) : ''
  }
  const metaOf = (v: MyChannelVideoItem) => {
    const ago = agoText(v)
    return ago ? t('channel.videoMeta', { views: formatCount(viewsOf(v), i18n.language), ago }) : t('channel.videoViews', { count: formatCount(viewsOf(v), i18n.language) })
  }
  const openVideo = (v: MyChannelVideoItem) => {
    setTab('home')
    play(v)
  }

  return (
    <Screen loading={query.isLoading} padded={false} refreshing={query.isRefetching} onRefresh={() => void query.refetch()}>
      {data?.bannerImageUrl && /^https?:\/\//.test(data.bannerImageUrl) ? (
        <View style={styles.banner}>
          <Image source={{ uri: data.bannerImageUrl }} style={StyleSheet.absoluteFill} resizeMode="cover" />
        </View>
      ) : null}
      <View style={styles.header}>
        <View style={styles.headRow}>
          {data?.profileImageUrl && /^https?:\/\//.test(data.profileImageUrl) ? (
            <Image source={{ uri: data.profileImageUrl }} style={styles.avatar} />
          ) : (
            <View style={[styles.avatar, styles.avatarPh]}>
              <Text style={styles.avatarInitial}>{Array.from(name)[0]?.toUpperCase() ?? '?'}</Text>
            </View>
          )}
          <View style={styles.headText}>
            <Text style={styles.name} numberOfLines={2}>{name}</Text>
            <Text style={styles.stats} testID="channel-meta-line">
              {t('channel.metaLine', { followers: formatCount(data?.subscriberCount ?? 0, i18n.language), videos: formatCount(data?.videoCount ?? 0, i18n.language) })}
            </Text>
            <ChannelMetaLine nationality={data?.nationality ?? data?.country} residence={data?.residenceCountry} mainField={data?.mainField} />
          </View>
        </View>
        {intro ? (
          <Pressable onPress={() => setTab('about')} accessibilityRole="button" style={styles.introRow}>
            <Text style={styles.shortBio} numberOfLines={1}>{intro}</Text>
            <Text style={styles.more}>{t('channel.more')}</Text>
          </Pressable>
        ) : null}
        <View style={styles.actions}>
          {own ? (
            <View style={styles.flex}>
              <Button label={t('channel.manage')} onPress={() => router.push('/studio/channel')} />
            </View>
          ) : (
            <View style={styles.flex}>
              <Button
                label={!isAuthenticated ? t('channel.loginToFollow') : data?.subscribed ? t('channel.following') : t('channel.follow')}
                variant={data?.subscribed ? 'secondary' : 'primary'}
                loading={follow.isPending}
                onPress={() => (isAuthenticated ? follow.mutate() : router.push('/login'))}
              />
            </View>
          )}
        </View>
        <View style={styles.actions}>
          {!own && data?.canSendCastingOffer ? (
            <View style={styles.flex}>
              <Button
                label={t('channel.sendCastingOffer')}
                variant="secondary"
                onPress={() => router.push({ pathname: '/web', params: { path: `/ko/my/casting/new?talent=${id}` } })}
              />
            </View>
          ) : null}
          <View style={styles.flex}>
            <Button
              label={t('channel.share')}
              variant="secondary"
              onPress={() => void Share.share({ message: `${name} ${WEB_URL.replace(/\/$/, '')}/${i18n.language}/channel/${id}` })}
            />
          </View>
        </View>
      </View>

      <View style={styles.tabs} accessibilityRole="tablist">
        {(['home', 'videos', 'about'] as const).map((k) => (
          <Pressable
            key={k}
            accessibilityRole="tab"
            accessibilityState={{ selected: tab === k }}
            onPress={() => setTab(k)}
            style={[styles.tab, tab === k && styles.tabOn]}
            testID={`channel-tab-${k}`}
          >
            <Text style={[styles.tabText, tab === k && styles.tabTextOn]} numberOfLines={1}>
              {k === 'home' ? t('channel.tabHome') : k === 'videos' ? t('channel.tabVideoList') : t('channel.tabAbout')}
            </Text>
          </Pressable>
        ))}
      </View>

      <View style={styles.body}>
        {tab === 'home' ? (
          <View>
            {current ? (
              <View>
                {current.embedStatus === 'NOT_FOUND' || current.embedStatus === 'RESTRICTED' ? (
                  <View style={styles.blocked}>
                    <Text style={styles.blockedText}>
                      {current.embedStatus === 'NOT_FOUND' ? t('channel.embedNotFound') : t('channel.embedRestricted')}
                    </Text>
                  </View>
                ) : playing && selectedId === current.videoId ? (
                  <NativeVideoPlayer key={current.videoId} videoUrl={current.videoUrl} autoplay portrait={isShorts(current)} />
                ) : (
                  <Pressable style={styles.poster} onPress={() => play(current)} accessibilityRole="button" accessibilityLabel={current.title}>
                    {thumbOf(current) ? <Image source={{ uri: thumbOf(current) ?? '' }} style={StyleSheet.absoluteFill} /> : null}
                    <View style={styles.playBtn}>
                      <Text style={styles.playIcon}>▶</Text>
                    </View>
                  </Pressable>
                )}
                <Text style={styles.videoTitle}>{current.title}</Text>
                <Text style={styles.muted}>{metaOf(current)}</Text>
              </View>
            ) : videosQuery.isLoading ? null : (
              <View style={styles.noFeatured} testID="channel-no-featured">
                <Text style={styles.placeholderIcon}>▶</Text>
                <Text style={styles.placeholderText}>{t('channel.noFeaturedVideo')}</Text>
              </View>
            )}
            {videos.length > 0 ? <Text style={styles.section}>{t('channel.latestVideos')}</Text> : null}
            {videos.slice(0, 4).map((v) => (
              <VideoRow key={v.videoId} v={v} thumb={thumbOf(v)} meta={metaOf(v)} shortsLabel={isShorts(v) ? t('channel.shortsBadge') : null} onPress={() => openVideo(v)} compact />
            ))}
          </View>
        ) : tab === 'videos' ? (
          videos.length ? (
            <View style={styles.gap}>
              {videos.map((v) => (
                <VideoRow key={v.videoId} v={v} thumb={thumbOf(v)} meta={metaOf(v)} shortsLabel={isShorts(v) ? t('channel.shortsBadge') : null} onPress={() => openVideo(v)} />
              ))}
            </View>
          ) : videosQuery.isLoading ? null : (
            <EmptyState title={t('channel.noVideos')} />
          )
        ) : (
          <View style={styles.gap}>
            <ProfileTab data={data} />
            <CareerTab careers={data?.careers ?? []} legacy={data?.careerText ?? ''} />
          </View>
        )}
      </View>
    </Screen>
  )
}

/** 유튜브식 영상 행: 16:9 썸네일 + 제목 + '조회수 N회 · 3일 전'. compact 는 썸네일 왼쪽 작은 크기. */
function VideoRow({ v, thumb, meta, shortsLabel, onPress, compact = false }: { v: MyChannelVideoItem; thumb: string | null; meta: string; shortsLabel: string | null; onPress: () => void; compact?: boolean }) {
  return (
    <Pressable style={compact ? styles.rowCompact : styles.rowFull} onPress={onPress} accessibilityRole="button" accessibilityLabel={v.title} testID="channel-video-row">
      <View style={compact ? styles.rowThumbCompact : styles.rowThumb}>
        {thumb ? <Image source={{ uri: thumb }} style={StyleSheet.absoluteFill} /> : null}
        {shortsLabel ? <Text style={styles.shorts}>{shortsLabel}</Text> : null}
      </View>
      <View style={compact ? styles.rowTextCompact : styles.rowText}>
        <Text style={styles.cellTitle} numberOfLines={2}>{v.title}</Text>
        <Text style={styles.cellMeta} numberOfLines={1}>{meta}</Text>
      </View>
    </Pressable>
  )
}

function ProfileTab({ data }: { data: Awaited<ReturnType<typeof publicPlatformApi.channel>> | undefined }) {
  const { t } = useTranslation()
  if (!data) return null
  const facts: Array<[string, string]> = []
  const nat = (data.nationality ?? data.country ?? '').toUpperCase()
  if (nat) facts.push([t('channel.profileNationality'), t(`nationality.${nat}`)])
  if (data.residenceCountry) facts.push([t('channel.profileResidence'), t(`nationality.${data.residenceCountry}`)])
  if (data.ageBand) facts.push([t('channel.profileAge'), t(`channel.ageBand.${data.ageBand}`)])
  if ((data.languages ?? []).length) facts.push([t('channel.profileLanguages'), (data.languages ?? []).map((l) => t(`languages.${l}`)).join(', ')])
  if ((data.categories ?? []).length)
    facts.push([
      t('channel.profileSpecialties'),
      (data.categories ?? []).map((c) => {
        const code = toRecruitFieldCode(c)
        return code ? t(`recruitField.${code}`) : c
      }).join(', '),
    ])
  const texts: Array<[string, string]> = []
  if (data.bio?.trim()) texts.push([t('channel.profileIntro'), data.bio.trim()])
  if (data.introText?.trim()) texts.push([t('channel.extraIntroTab'), data.introText.trim()])
  if (data.channelDescription?.trim()) texts.push([t('channel.description'), data.channelDescription.trim()])
  if (data.talents?.trim()) texts.push([t('channel.profileTalents'), data.talents.trim()])
  const sns = data.snsLinks ?? []
  if (!facts.length && !texts.length && !sns.length) return <EmptyState title={t('channel.profileEmpty')} />
  return (
    <View style={styles.gap}>
      {facts.map(([k, v]) => (
        <View key={k}>
          <Text style={styles.label}>{k}</Text>
          <Text style={styles.value}>{v}</Text>
        </View>
      ))}
      {texts.map(([k, v]) => (
        <View key={k}>
          <Text style={styles.label}>{k}</Text>
          <Text style={styles.value}>{v}</Text>
        </View>
      ))}
      {sns.length ? (
        <View>
          <Text style={styles.label}>{t('channel.profileSns')}</Text>
          {sns.map((s, i) => (
            <Pressable key={`${s.platform}-${i}`} onPress={() => void Linking.openURL(s.url)} accessibilityRole="link">
              <Text style={styles.link}>{s.platform}</Text>
            </Pressable>
          ))}
        </View>
      ) : null}
    </View>
  )
}

function CareerTab({ careers, legacy }: { careers: ChannelCareerRow[]; legacy: string }) {
  const { t } = useTranslation()
  const groups = CAREER_CATEGORIES.map((cat) => ({ cat, rows: careers.filter((c) => c.category === cat) })).filter((g) => g.rows.length)
  if (!groups.length && !legacy.trim()) return <EmptyState title={t('channel.careerEmpty')} />
  return (
    <View style={styles.gap}>
      {groups.map((g) => (
        <View key={g.cat}>
          <Text style={styles.label}>{t(`channel.careerCategory.${g.cat}`)}</Text>
          {g.rows.map((c) => (
            <View key={c.id} style={styles.careerItem}>
              <Text style={styles.value}>{c.title}</Text>
              <Text style={styles.muted}>
                {[c.organization, formatCareerPeriod(c.periodStart, c.periodEnd, t('channel.present'))].filter(Boolean).join(' · ')}
              </Text>
              {c.description ? <Text style={styles.desc}>{c.description}</Text> : null}
            </View>
          ))}
        </View>
      ))}
      {legacy.trim() ? (
        <View>
          <Text style={styles.label}>{t('channel.careerLegacy')}</Text>
          <Text style={styles.value}>{legacy.trim()}</Text>
        </View>
      ) : null}
    </View>
  )
}

const styles = StyleSheet.create({
  banner: { width: '100%', aspectRatio: 4, backgroundColor: '#ece6ff', overflow: 'hidden' },
  header: { paddingHorizontal: 16, paddingTop: 16, gap: 6 },
  headRow: { flexDirection: 'row', alignItems: 'center', gap: 14 },
  headText: { flex: 1, minWidth: 0, gap: 2 },
  introRow: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: 4 },
  more: { fontSize: 13, fontWeight: '700', color: colors.purple },
  noFeatured: { width: '100%', aspectRatio: 16 / 9, borderRadius: radius.card, backgroundColor: colors.heroStart, alignItems: 'center', justifyContent: 'center', gap: 4, marginBottom: 12 },
  placeholderIcon: { fontSize: 22, color: '#9ca3af' },
  placeholderText: { fontSize: 14, fontWeight: '600', color: '#6b7280' },
  rowFull: { gap: 6 },
  rowThumb: { width: '100%', aspectRatio: 16 / 9, borderRadius: 10, overflow: 'hidden', backgroundColor: '#eee' },
  rowText: { paddingHorizontal: 2 },
  rowCompact: { flexDirection: 'row', gap: 10, marginBottom: 10 },
  rowThumbCompact: { width: 160, aspectRatio: 16 / 9, borderRadius: 8, overflow: 'hidden', backgroundColor: '#eee' },
  rowTextCompact: { flex: 1, minWidth: 0 },
  avatar: { width: 72, height: 72, borderRadius: 36, backgroundColor: '#eee' },
  avatarPh: { alignItems: 'center', justifyContent: 'center', backgroundColor: colors.heroStart },
  avatarInitial: { fontSize: 28, fontWeight: '800', color: colors.purple },
  name: { fontSize: 22, fontWeight: '800', color: colors.text, marginTop: 4 },
  shortBio: { flexShrink: 1, fontSize: 14, color: colors.text },
  stats: { fontSize: 13, color: colors.muted, marginTop: 2 },
  actions: { flexDirection: 'row', gap: 8, marginTop: 10 },
  flex: { flex: 1 },
  tabs: { flexDirection: 'row', marginTop: 14, paddingHorizontal: 8, borderBottomWidth: 1, borderColor: colors.border },
  tab: {
    flex: 1,
    paddingVertical: 10,
    alignItems: 'center',
    borderTopLeftRadius: 10,
    borderTopRightRadius: 10,
    backgroundColor: '#f6f6f8',
    marginHorizontal: 2,
  },
  tabOn: { backgroundColor: '#fff', borderWidth: 1, borderBottomWidth: 0, borderColor: colors.border },
  tabText: { fontSize: 14, fontWeight: '600', color: colors.muted },
  tabTextOn: { color: colors.text },
  body: { padding: 16 },
  poster: { width: '100%', aspectRatio: 16 / 9, backgroundColor: '#111', borderRadius: radius.card, overflow: 'hidden', alignItems: 'center', justifyContent: 'center', marginBottom: 12 },
  playBtn: { width: 64, height: 64, borderRadius: 32, backgroundColor: 'rgba(0,0,0,0.7)', alignItems: 'center', justifyContent: 'center' },
  playIcon: { color: '#fff', fontSize: 26 },
  blocked: { width: '100%', aspectRatio: 16 / 9, backgroundColor: '#111', borderRadius: radius.card, alignItems: 'center', justifyContent: 'center', padding: 16, marginBottom: 12 },
  blockedText: { color: '#fff', textAlign: 'center' },
  videoTitle: { fontSize: 17, fontWeight: '700', color: colors.text },
  muted: { fontSize: 12, color: colors.muted },
  hint: { fontSize: 11, color: colors.muted, marginBottom: 8 },
  section: { fontSize: 15, fontWeight: '700', color: colors.text, marginTop: 16, marginBottom: 8 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between' },
  cell: { width: '48.5%', marginBottom: 12 },
  cellThumb: { width: '100%', aspectRatio: 16 / 9, borderRadius: 8, overflow: 'hidden', backgroundColor: '#eee' },
  cellOn: { borderWidth: 2, borderColor: colors.purple },
  shorts: { position: 'absolute', top: 4, left: 4, backgroundColor: '#dc2626', color: '#fff', fontSize: 10, fontWeight: '800', paddingHorizontal: 4, borderRadius: 3 },
  cellTitle: { fontSize: 13, fontWeight: '600', color: colors.text, marginTop: 4 },
  cellMeta: { fontSize: 11, color: colors.muted },
  gap: { gap: 14 },
  label: { fontSize: 12, fontWeight: '700', color: colors.muted, marginBottom: 2 },
  value: { fontSize: 14, color: colors.text, lineHeight: 20 },
  desc: { fontSize: 13, color: colors.text, marginTop: 2 },
  link: { fontSize: 14, color: colors.purple, fontWeight: '600', paddingVertical: 4 },
  careerItem: { borderLeftWidth: 2, borderColor: '#e4dcff', paddingLeft: 10, marginTop: 6 },
})
