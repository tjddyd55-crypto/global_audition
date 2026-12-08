'use client'

import { useQuery } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { apiClient } from '@/shared/api/client'

type WithdrawalPolicy = { auditionId: string; deadlineDate: string | null; auditionZone: string; refundUntilDeadline: boolean }

/** 철회·환불 사전 안내(오디션 상세 하단·지원 화면 결제 전). 마감일은 서버가 오디션 시간대로 계산한 날짜. */
export function WithdrawalPolicyNotice({ auditionId, className = '' }: { auditionId: string; className?: string }) {
  const t = useTranslations('withdraw')
  const policy = useQuery({
    queryKey: ['audition', auditionId, 'withdrawal-policy'],
    queryFn: async () => (await apiClient.get<WithdrawalPolicy>(`/public/auditions/${auditionId}/withdrawal-policy`)).data,
    enabled: !!auditionId,
    staleTime: 5 * 60_000,
  })
  const p = policy.data
  if (!p || !p.refundUntilDeadline) return null
  return (
    <div data-testid="withdrawal-policy-notice" className={`rounded-xl border border-gray-200 bg-white px-3 py-2 text-xs leading-relaxed text-gray-600 ${className}`}>
      <p className="mb-0.5 text-sm font-semibold text-gray-900">{t('policyTitle')}</p>
      <p>{p.deadlineDate ? t('policyNotice', { deadline: p.deadlineDate }) : t('policyNoticeNoDeadline')}</p>
    </div>
  )
}
