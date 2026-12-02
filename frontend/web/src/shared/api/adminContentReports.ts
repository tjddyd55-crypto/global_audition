import { apiClient } from './client'

export type AdminContentReport = {
  id: string
  targetType: string
  targetId: string
  subjectUserId: string
  reporterUserId: string
  reason: string
  detail: string | null
  status: string
  resolutionNote: string | null
  handledAt: string | null
  createdAt: string | null
}

function mapRow(raw: Record<string, unknown>): AdminContentReport {
  return {
    id: String(raw.id ?? ''),
    targetType: String(raw.targetType ?? ''),
    targetId: String(raw.targetId ?? ''),
    subjectUserId: String(raw.subjectUserId ?? ''),
    reporterUserId: String(raw.reporterUserId ?? ''),
    reason: String(raw.reason ?? ''),
    detail: raw.detail != null ? String(raw.detail) : null,
    status: String(raw.status ?? ''),
    resolutionNote: raw.resolutionNote != null ? String(raw.resolutionNote) : null,
    handledAt: raw.handledAt != null ? String(raw.handledAt) : null,
    createdAt: raw.createdAt != null ? String(raw.createdAt) : null,
  }
}

export const adminContentReportsApi = {
  list: async (status?: string): Promise<AdminContentReport[]> => {
    const { data } = await apiClient.get<unknown>('/admin/content-reports', { params: status ? { status } : undefined })
    const arr = Array.isArray(data) ? data : []
    return arr.map((x) => mapRow(x as Record<string, unknown>))
  },
  resolve: async (id: string, body: { status: string; note?: string }): Promise<void> => {
    await apiClient.post(`/admin/content-reports/${id}/resolve`, body)
  },
}