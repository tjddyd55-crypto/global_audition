import type { AuditionStatus } from '@/shared/types/audition'

const EDITOR_STATUS_KEYS: Record<AuditionStatus, 'statusDraft' | 'statusOpen' | 'statusClosed' | 'statusCancelled'> = {
  DRAFT: 'statusDraft',
  OPEN: 'statusOpen',
  CLOSED: 'statusClosed',
  CANCELLED: 'statusCancelled',
}

/** 에디터 미리보기 상태 라벨. 카탈로그 editor.* 키를 반환한다. */
export function editorStatusMessageKey(status: string): 'statusDraft' | 'statusOpen' | 'statusClosed' | 'statusCancelled' | null {
  if (status === 'DRAFT' || status === 'OPEN' || status === 'CLOSED' || status === 'CANCELLED') {
    return EDITOR_STATUS_KEYS[status]
  }
  return null
}
