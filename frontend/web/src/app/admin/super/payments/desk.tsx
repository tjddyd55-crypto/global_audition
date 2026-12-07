import { formatMinorGrouped } from '@/shared/money/minor'
import { formatCount } from '@/shared/money/currency'

export function adminError(error: unknown): string {
  if (typeof error === 'object' && error !== null && 'response' in error) {
    const data = (error as { response?: { data?: { message?: string } } }).response?.data
    if (data?.message) return data.message
  }
  return '요청에 실패했습니다.'
}

const PAYMENT_ERROR_LABEL: Record<string, string> = {
  RESOLUTION_REASON_REQUIRED: '확인 처리 사유를 2자 이상 입력해 주세요.',
  RESOLUTION_REASON_TOO_LONG: '확인 처리 사유는 400자 이하로 입력해 주세요.',
  ERROR_NOT_OPEN: '이미 처리된 오류입니다.',
  ERROR_NOT_FOUND: '오류 기록을 찾을 수 없습니다.',
  NOT_RETRYABLE: '재시도할 수 없는 오류입니다. 내용을 확인한 뒤 확인 처리하세요.',
}

export function paymentErrorMessage(error: unknown): string {
  const raw = adminError(error)
  return PAYMENT_ERROR_LABEL[raw] ?? raw
}

export function money(amount: number | null | undefined, currency: string | null | undefined): string {
  if (!currency) return '—'
  return formatMinorGrouped(amount, currency, 'ko')
}

export function count(value: number | null | undefined): string {
  return formatCount(value ?? 0, 'ko')
}

export function envLabel(environment: string | null | undefined): string {
  if (environment === 'LIVE') return 'LIVE'
  if (environment === 'TEST') return 'TEST'
  if (environment === 'MOCK') return 'MOCK'
  return environment || '—'
}
