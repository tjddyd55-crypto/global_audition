'use client'

import { useState } from 'react'
import { useTranslations } from 'next-intl'
import { Link } from '@/i18n.config'
import { PAGE_CONTAINER } from '@/shared/ui/specClasses'

type ApplicantManagementHeaderProps = {
  backHref: string
  backLabel: string
  title: string
  subtitle?: string
  applicantTotalCount: number
  maxRoundNumber?: number | null
}

export default function ApplicantManagementHeader({
  backHref,
  backLabel,
  title,
  subtitle,
  applicantTotalCount,
  maxRoundNumber,
}: ApplicantManagementHeaderProps) {
  const t = useTranslations('agency')
  const tv = useTranslations('video')
  const [expanded, setExpanded] = useState(false)
  // 페이지와 함께 스크롤된다(고정하지 않음). 긴 설명은 2줄로 접고 '더보기'로 펼친다.
  return (
    <div className="border-b border-violet-200/80 bg-gradient-to-b from-violet-100/95 to-white">
      <div className={`${PAGE_CONTAINER}`} style={{ paddingTop: 12, paddingBottom: 12 }}>
        <Link href={backHref} className="text-sm font-medium text-violet-700 no-underline hover:underline">
          {backLabel}
        </Link>
        <div className="mt-2 flex flex-wrap items-baseline gap-x-2 gap-y-1">
          <h1 className="text-lg font-bold leading-snug tracking-tight text-gray-900 md:text-2xl">{title}</h1>
          <span className="whitespace-nowrap rounded-full bg-violet-100 px-2 py-0.5 text-xs font-semibold text-violet-700" data-testid="applicant-total">
            {t('totalApplicants', { n: applicantTotalCount })}
            {maxRoundNumber != null ? ` · ${t('maxRoundSuffix', { n: maxRoundNumber })}` : null}
          </span>
        </div>
        {subtitle ? (
          <div className="mt-1">
            <p className={`text-sm leading-relaxed text-gray-600 ${expanded ? '' : 'line-clamp-2'}`} data-testid="applicant-subtitle">{subtitle}</p>
            {subtitle.length > 80 ? (
              <button type="button" className="mt-0.5 text-xs font-medium text-violet-700" aria-expanded={expanded} onClick={() => setExpanded(v => !v)}>
                {expanded ? tv('collapse') : tv('more')}
              </button>
            ) : null}
          </div>
        ) : null}
      </div>
    </div>
  )
}
