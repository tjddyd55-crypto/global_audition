import { useQueries, useQuery } from '@tanstack/react-query'
import { Platform } from 'react-native'
import { contentTranslationApi } from '../api/endpoints'
import type { AuditionDto, PublicChannelDetail } from '../api/types'
import { localizeCareer, localizePosting, localizeProfile, type PublicView } from './publicFields'

function options(type: string, id: string | undefined, locale: string, viewer?: string) {
  return {
    queryKey: ['public-translation', type, id, locale, viewer],
    enabled: Platform.OS === 'android' && !!id && !!locale,
    queryFn: async (): Promise<PublicView | null> => contentTranslationApi.view(type, id!, locale, false),
    retry: false,
    staleTime: 15000,
    refetchInterval: (query: { state: { data?: PublicView | null; dataUpdateCount: number; status: string } }): number | false => {
      const { data, dataUpdateCount, status } = query.state
      return status === 'success' && data?.jobId && !data.errorCode && dataUpdateCount < 5 ? 3000 : false
    },
  }
}

export function useCardIntro(userId: string | undefined, locale: string, viewer?: string) {
  return useQuery(options('USER_INTRO', userId, locale, viewer)).data
}

export function usePostingFields(source: AuditionDto | undefined, id: string, locale: string, viewer?: string) {
  const enabled = source && source.translationOrigin !== 'MANUAL' && ['OPEN', 'CLOSED'].includes(source.status)
  const view = useQuery(options('AUDITION_POSTING', enabled ? id : undefined, locale, viewer))
  return source && view.data && Platform.OS === 'android' ? localizePosting(source, view.data) : source
}

export function useChannelFields(source: PublicChannelDetail | undefined, locale: string, about: boolean, viewer?: string) {
  const hasIntro = source && (source.shortBio || source.bio || source.introText || source.talents || source.careerText)
  const intro = useQuery(options('USER_INTRO', hasIntro ? source?.userId : undefined, locale, viewer))
  const channel = useQuery(options('CHANNEL_DESCRIPTION', source?.channelDescription ? source.channelId ?? undefined : undefined, locale, viewer))
  const rows = about && Platform.OS === 'android' ? source?.careers ?? [] : []
  const careers = useQueries({ queries: rows.map(row => options('CHANNEL_CAREER', row.id, locale, viewer)) })
  if (!source || Platform.OS !== 'android') return source
  const result = localizeProfile(source, intro.data, channel.data)
  if (rows.length) result.careers = rows.map((row, i) => localizeCareer(row, careers[i]?.data))
  return result
}
