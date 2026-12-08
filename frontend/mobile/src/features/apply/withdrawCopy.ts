/** 철회 안내 문구 계산(순수 함수 — jest 용, http 를 import 하지 않는다). 반환 여부는 서버 판정값을 그대로 쓴다. */
import { formatCount } from '../../../../web/src/shared/money/currency'

export type WithdrawalPreview = {
  applicationId: string
  status: string
  alreadyWithdrawn: boolean
  refundEligible: boolean
  rail: 'POINT' | 'CREDIT' | 'NONE'
  points: number
  paidCredits: number
  freeCredits: number
  deadlineAt: string | null
  deadlineDate: string | null
  auditionZone: string
}

export type WithdrawalResult = {
  applicationId: string
  status: string
  refunded: boolean
  rail: 'POINT' | 'CREDIT' | 'NONE'
  points: number
  paidCredits: number
  freeCredits: number
  withdrawnAt: string
}

/** 금액 표시: 포인트 `3,000 P`, 크레딧 `3 C`. */
export function refundAmountLabel(v: { rail: string; points: number; paidCredits: number; freeCredits: number }): string {
  if (v.rail === 'POINT') return `${formatCount(v.points)} P`
  if (v.rail === 'CREDIT') return `${formatCount(v.paidCredits + v.freeCredits)} C`
  return ''
}

type T = (key: string, values?: Record<string, string>) => string

export function withdrawConfirmMessage(p: WithdrawalPreview, t: T): string {
  const deadline = p.deadlineDate ?? '—'
  return p.refundEligible
    ? `${t('withdraw.confirmTitle')}\n\n${t('withdraw.confirmRefund', { deadline, amount: refundAmountLabel(p) })}`
    : `${t('withdraw.confirmTitle')}\n\n${t('withdraw.confirmNoRefund', { deadline })}`
}

export function withdrawResultMessage(r: WithdrawalResult, t: T): string {
  return r.refunded ? t('withdraw.doneRefund', { amount: refundAmountLabel(r) }) : t('withdraw.doneNoRefund')
}

export type WithdrawalPolicy = { auditionId: string; deadlineDate: string | null; auditionZone: string; refundUntilDeadline: boolean }

/** 지원 전 사전 안내 문구. 마감일은 서버가 오디션 시간대로 계산한 날짜를 그대로 쓴다. */
export function withdrawalPolicyNotice(p: WithdrawalPolicy | null | undefined, t: T): string | null {
  if (!p || !p.refundUntilDeadline) return null
  return p.deadlineDate ? t('withdraw.policyNotice', { deadline: p.deadlineDate }) : t('withdraw.policyNoticeNoDeadline')
}
