/**
 * 공개 채널(홈 캐러셀·채널 목록·채널 상세) react-query 캐시 규칙. 웹·앱 공용(순수 모듈).
 * 채널 공개 여부·프로필·대표 영상을 바꾸면 이 키들을 무효화해 바로 반영한다.
 */
export const PUBLIC_CHANNEL_QUERY_ROOTS = [
  'home-channels',
  'channels-public',
  'public-channels',
  'public-channel',
  'public-channel-videos',
] as const

/** 공개 채널 목록은 1분 동안 신선한 것으로 보고, 포커스 복귀 시 다시 가져온다. */
export const PUBLIC_CHANNEL_STALE_MS = 60_000

export const publicChannelQueryOptions = {
  staleTime: PUBLIC_CHANNEL_STALE_MS,
  refetchOnWindowFocus: true,
} as const

type InvalidatingClient = { invalidateQueries: (filters: { queryKey: readonly unknown[] }) => Promise<unknown> | unknown }

export function invalidatePublicChannelQueries(client: InvalidatingClient): Promise<unknown[]> {
  return Promise.all(PUBLIC_CHANNEL_QUERY_ROOTS.map((root) => client.invalidateQueries({ queryKey: [root] })))
}
