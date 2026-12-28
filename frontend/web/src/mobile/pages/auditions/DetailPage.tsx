'use client'

import { useParams } from 'next/navigation'
import { useTranslations } from 'next-intl'
import { useAuditionDetailState } from '@/shared/audition/useAuditionDetailState'
import PageSurface from '@/components/layout/PageSurface'
import CenteredPageState from '@/components/layout/CenteredPageState'
import { TranslationNotice, useContentTranslation } from '@/components/i18n/TranslatedField'
import { overlayPosting } from '@/shared/i18n/postingTranslation'
import MobileAuditionDetailSummary from './components/MobileAuditionDetailSummary'
import MobileAuditionApplyBar from './components/MobileAuditionApplyBar'
import { AuditionVoteRankingLinks } from '@/components/audition/AuditionVoteRankingLinks'
import { WithdrawalPolicyNotice } from '@/components/application/WithdrawalPolicyNotice'
import { SharePageButton } from '@/components/share/SharePageButton'
import { auditionHeadlineTitle } from '@/shared/types/audition'

export default function MobileAuditionDetailPage() {
  const params = useParams()
  const id = params.id as string
  const t = useTranslations('common')
  const tDetail = useTranslations('auditionDetail')
  const { audition, isLoading, error, alreadyApplied, applyBlocked, isOpen } = useAuditionDetailState(id)
  const posting = useContentTranslation('AUDITION_POSTING', id)

  if (isLoading) {
    return (
      <CenteredPageState className="min-h-screen">
        <div className="text-xl">{t('loading')}</div>
      </CenteredPageState>
    )
  }

  if (error || !audition) {
    return (
      <CenteredPageState className="min-h-screen">
        <div className="text-xl text-red-600">{tDetail('loadFailed')}</div>
      </CenteredPageState>
    )
  }

  const shown = overlayPosting(audition, posting.view)

  return (
    <PageSurface>
      <div className="px-4 pt-2 empty:hidden" data-testid="posting-translation-notice">
        <TranslationNotice view={posting.view} showOriginal={posting.showOriginal} onToggle={posting.setShowOriginal} />
      </div>
      <MobileAuditionDetailSummary
        audition={shown}
        isOpen={isOpen}
        alreadyApplied={alreadyApplied}
        applyBlocked={applyBlocked}
      />
      <AuditionVoteRankingLinks auditionId={id} votingEnabled={audition.votingEnabled !== false} />
      {/* 지원 버튼: 하단 고정 바 대신 본문 끝 인라인 버튼(스크롤해서 도달). 상태 분기는 그대로. */}
      <MobileAuditionApplyBar
        audition={audition}
        auditionId={id}
        alreadyApplied={alreadyApplied}
        applyBlocked={applyBlocked}
      />
      {audition ? <SharePageButton title={auditionHeadlineTitle(audition)} /> : null}
      <div className="px-4 pb-6"><WithdrawalPolicyNotice auditionId={id} /></div>
    </PageSurface>
  )
}
