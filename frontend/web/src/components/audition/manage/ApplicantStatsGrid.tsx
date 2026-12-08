'use client'

import { useTranslations } from 'next-intl'

type ApplicantStatsGridProps = {
  stats: {
    total: number
    submitted: number
    reviewing: number
    accepted: number
    rejected: number
    withdrawn?: number
  }
}

/** 지원 현황을 한 줄 요약으로 보여 준다(모바일에서 큰 카드 5개가 화면 절반을 차지하던 것을 줄임). */
export default function ApplicantStatsGrid({ stats }: ApplicantStatsGridProps) {
  const tAgency = useTranslations('agency')
  const tStatus = useTranslations('status')
  const items: { label: string; value: number; color: string }[] = [
    { label: tAgency('all'), value: stats.total, color: 'text-violet-700' },
    { label: tAgency('waitingUnreviewed'), value: stats.submitted, color: 'text-gray-900' },
    { label: tStatus('underReview'), value: stats.reviewing, color: 'text-blue-700' },
    { label: tStatus('accepted'), value: stats.accepted, color: 'text-green-700' },
    { label: tStatus('rejected'), value: stats.rejected, color: 'text-red-700' },
    ...(stats.withdrawn ? [{ label: tStatus('withdrawn'), value: stats.withdrawn, color: 'text-gray-500' }] : []),
  ]
  return (
    <dl
      data-testid="applicant-stats"
      className="flex flex-wrap items-center gap-x-3 gap-y-1 rounded-xl border border-gray-200 bg-white px-3 py-2 text-sm"
    >
      {items.map((item) => (
        <div key={item.label} className="flex items-baseline gap-1">
          <dt className="text-gray-600">{item.label}</dt>
          <dd className={`font-bold tabular-nums ${item.color}`}>{item.value}</dd>
        </div>
      ))}
    </dl>
  )
}
