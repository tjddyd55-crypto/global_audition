import { apiClient } from './client'

export type VideoLinkValidation = {
  status: 'VERIFIED' | 'UNAVAILABLE' | 'UNVERIFIED' | 'UNSUPPORTED' | string
  reason: string | null
  provider: string | null
  normalizedUrl: string | null
  thumbnailUrl: string | null
  title: string | null
  durationSeconds: number | null
  checkedAt: string | null
}

export async function validateVideoLink(url: string, purpose: 'AUDITION' | 'CHANNEL' = 'AUDITION') {
  const { data } = await apiClient.post<VideoLinkValidation>('/me/video-links/validate', { url, purpose })
  return data
}

export async function recheckApplicationVideos(applicationId: string) {
  const { data } = await apiClient.post(`/applications/${applicationId}/videos/recheck`)
  return data
}
