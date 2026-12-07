'use client'

import type { ReactNode } from 'react'
import { useTranslations } from 'next-intl'
import { formatCount } from '@/shared/money/currency'

export type RoundTabValue = 'all' | number

type ApplicantRoundTabsProps = {
  value: RoundTabValue
  maxRound: number
  applicantTotalCount: number
  getRoundCount: (round: number) => number
  onChange: (next: RoundTabValue) => void
  /** 같은 줄 끝에 붙일 필터(예: ★ 관심). */
  children?: ReactNode
  ariaLabel?: string
}

export default function ApplicantRoundTabs({
  value,
  maxRound,
  applicantTotalCount,
  getRoundCount,
  onChange,
  children,
  ariaLabel,
}: ApplicantRoundTabsProps) {
  const t = useTranslations('agency')
  return (
    <div className="flex flex-col gap-2">
      <div className="-mx-1 flex gap-2 overflow-x-auto pb-1" role="group" aria-label={ariaLabel}>
        <button
          type="button"
          onClick={() => onChange('all')}
          className={
            value === 'all'
              ? 'min-h-9 shrink-0 whitespace-normal break-words rounded-full bg-violet-600 px-3 py-1.5 text-sm font-semibold text-white shadow-sm'
              : 'min-h-9 shrink-0 whitespace-normal break-words rounded-full border border-gray-200 bg-white px-3 py-1.5 text-sm font-medium text-gray-800 hover:bg-gray-50'
          }
        >
          {t('allWithCount', { n: applicantTotalCount })}
        </button>
        {/* 단일 차수 공고는 '1차' 탭이 '전체'와 같아서 숨긴다. */}
        {Array.from({ length: maxRound > 1 ? maxRound : 0 }, (_, i) => i + 1).map((n) => {
          const c = getRoundCount(n)
          const active = value === n
          return (
            <button
              key={n}
              type="button"
              onClick={() => onChange(n)}
              className={
                active
                  ? 'min-h-9 shrink-0 whitespace-normal break-words rounded-full bg-violet-600 px-3 py-1.5 text-sm font-semibold text-white shadow-sm'
                  : 'min-h-9 shrink-0 whitespace-normal break-words rounded-full border border-gray-200 bg-white px-3 py-1.5 text-sm font-medium text-gray-800 hover:bg-gray-50'
              }
            >
              {t('roundWithCount', { n, count: formatCount(c) })}
            </button>
          )
        })}
        {children}
      </div>
    </div>
  )
}
