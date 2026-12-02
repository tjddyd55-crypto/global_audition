import { apiClient } from './client'
import { unwrapData } from './unwrap'

export type ContentReportTarget = 'CHANNEL_VIDEO' | 'CHANNEL_VIDEO_COMMENT' | 'APPLICATION_COMMENT'

export const contentSafetyApi = {
  report: async (payload: {
    targetType: ContentReportTarget
    targetId: string
    reason: string
    detail?: string
    blockUser?: boolean
  }): Promise<string> => {
    const data = unwrapData((await apiClient.post<unknown>('/me/content-reports', payload)).data) as { id: string }
    return data.id
  },
  blockUser: async (userId: string): Promise<void> => {
    await apiClient.post(`/me/user-blocks/${userId}`, {})
  },
  unblockUser: async (userId: string): Promise<void> => {
    await apiClient.delete(`/me/user-blocks/${userId}`)
  },
  listBlocks: async (): Promise<string[]> => unwrapData((await apiClient.get<unknown>('/me/user-blocks')).data) as string[],
}