'use client'

import Image from 'next/image'
import { format } from 'date-fns'
import { dateFnsLocale } from '@/shared/datetime/dateFnsLocale'
import type { ManageApplicantItem } from '@/shared/api/auditions'
import { BTN_SECONDARY } from '@/shared/ui/specClasses'
import { resolveVideoThumbnailUrl } from '@/shared/audition/videoThumbnail'
import { useLocale, useTranslations } from 'next-intl'
import { formatCount } from '@/shared/money/currency'
import {
  applicantStatusBadgeClass,
  applicantStatusMessageKey,
  nationalityCatalogKey,
} from '../detail/applicantDetailLabels'

function formatAppliedDate(createdAt: string | null | undefined, locale: string) {
  if (!createdAt) return '—'
  try {
    return format(new Date(createdAt), 'yyyy.MM.dd', { locale: dateFnsLocale(locale) })
  } catch {
    return '—'
  }
}

type ApplicantListRowProps = {
  app: ManageApplicantItem
  onOpen: () => void
  reviewControls?: React.ReactNode
}

export default function ApplicantListRow({ app, onOpen, reviewControls }: ApplicantListRowProps) {
  const locale = useLocale()
  const tAgency = useTranslations('agency')
  const tApply = useTranslations('apply')
  const tStatus = useTranslations('status')
  const tNat = useTranslations('nationality')
  const tVote = useTranslations('vote')
  const listThumb = resolveVideoThumbnailUrl(app.videoUrl, app.thumbnailUrl)
  const applied = formatAppliedDate(app.createdAt, locale)

  return (
    <div className="relative flex min-w-0 items-start gap-2" data-testid="applicant-row">
      {reviewControls}
    <button
      type="button"
      onClick={onOpen}
      className="flex min-w-0 w-full cursor-pointer gap-3 rounded-xl border border-gray-200 bg-white p-3 text-left shadow-sm transition hover:border-violet-200 hover:bg-violet-50/40 md:items-center md:gap-4 md:p-4"
    >
      <div className="relative h-16 w-14 shrink-0 overflow-hidden rounded-lg bg-gray-200 md:h-20 md:w-[4.5rem]">
        {listThumb ? (
          <Image src={listThumb} alt="" fill className="object-cover" sizes="72px" unoptimized />
        ) : (
          <div className="flex h-full w-full items-center justify-center bg-gradient-to-br from-violet-700/80 to-fuchsia-700/80 text-lg text-white">
            ▶
          </div>
        )}
      </div>
      <div className="min-w-0 flex-1">
        {app.applicantNumber ? <p className="mb-1 text-sm font-bold text-violet-700" data-testid="applicant-number">{tAgency(app.numberScopeRound ? 'reviewNumber' : 'receiptNumber', { n: app.applicantNumber, round: app.numberScopeRound ?? 0 })}</p> : null}
        <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
          <span className="font-semibold text-gray-900">{app.name || app.userName || tVote('applicantFallback')}</span>
          <span className="text-sm text-gray-500">
            {app.age != null ? tApply('ageAuto', { age: app.age }) : tAgency('ageUnknown')}
          </span>
          <span className="text-sm text-gray-500">
            {app.nationality ? tNat(nationalityCatalogKey(app.nationality)) : tAgency('nationalityUnknown')}
          </span>
        </div>
        <p className="mt-0.5 text-xs font-semibold text-violet-700">{tAgency('currentRoundNumber', { n: app.round })}</p>
        <div className="mt-0.5 flex flex-wrap items-center gap-2 text-xs text-gray-500">
          <span>{tAgency('snsCount', { n: formatCount(app.snsCount, locale) })}</span>
          <span>·</span>
          <span>{tAgency('appliedOn', { date: applied })}</span>
        </div>
      </div>
      <div className="flex shrink-0 flex-col items-end gap-2">
        <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${applicantStatusBadgeClass(app.status)}`}>
          {tStatus(applicantStatusMessageKey(app.status))}
        </span>
        <span className={`${BTN_SECONDARY} !w-auto !py-1.5 !text-xs`}>{tAgency('viewRow')}</span>
      </div>
    </button>
    </div>
  )
}
