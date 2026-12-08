'use client'

import { useParams } from 'next/navigation'
import { useRouter } from '@/i18n.config'
import { withNext } from '@/shared/auth/safeNext'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { applicationApi } from '@/shared/api/applications'
import { AuditionApplyForm } from '@/components/application/AuditionApplyForm'
import { auditionHeadlineTitle } from '@/shared/types/audition'
import { applyBlockedDisplayMessage } from '@/shared/audition/applyBlockedCopy'
import { mapApplySubmitError } from '@/shared/audition/mapApplySubmitError'
import { bindCatalogTranslator } from '@/shared/i18n/mapDisplayError'
import { useAuditionApplyPageState } from '@/shared/audition/useAuditionApplyPageState'
import { useAuditionApplySubmitGate } from '@/shared/audition/useAuditionApplySubmitGate'
import ApplyPageShell from '@/components/application/ApplyPageShell'
import ApplyPageGuardState from '@/components/application/ApplyPageGuardState'
import ApplyPageHeader from '@/components/application/ApplyPageHeader'
import { ApplyPaymentChoice, useApplyPayment } from '@/components/application/ApplyPaymentChoice'
import ApplyCreditNotice from '@/components/application/ApplyCreditNotice'
import { WithdrawalPolicyNotice } from '@/components/application/WithdrawalPolicyNotice'

export default function MobileAuditionApplyPage() {
  const params = useParams()
  const router = useRouter()
  const queryClient = useQueryClient()
  const t = useTranslations('common')
  const tApply = useTranslations('apply')
  const tPoints = useTranslations('points')
  const tDetail = useTranslations('auditionDetail')
  const tErr = useTranslations('errors')
  const tUploader = useTranslations('uploader')
  const translateError = bindCatalogTranslator({
    errors: (key) => tErr(key),
    uploader: (key) => tUploader(key),
  })
  const auditionId = params.id as string

  const {
    audition,
    isLoading,
    role,
    token,
    showCreditQueries,
    meProfile,
    meProfileFetched,
  } = useAuditionApplyPageState(auditionId)

  const {
    applyPolicySnapshot,
    applyPolicyError,
    creditBalanceAmount,
    creditGateReady,
    hasEnoughCredits,
    submitDisabled,
  } = useAuditionApplySubmitGate({ enabled: showCreditQueries })

  const payment = useApplyPayment(showCreditQueries)

  if (isLoading || !audition) {
    return (
      <div className="flex min-h-screen items-center justify-center">
        <div className="text-xl">{t('loading')}</div>
      </div>
    )
  }

  if (audition.status !== 'OPEN') {
    return (
      <ApplyPageGuardState
        message={tApply('notRecruiting')}
        href={`/auditions/${auditionId}`}
        linkLabel={tApply('backToDetailShort')}
        messageClassName="mb-4 text-red-600"
      />
    )
  }

  if (!token) {
    return (
      <ApplyPageGuardState
        message={tDetail('loginToApply')}
        href={withNext('/login', `/auditions/${auditionId}/apply`)}
        linkLabel={t('login')}
        messageClassName="mb-4"
      />
    )
  }

  if (role !== 'APPLICANT' && role !== 'ADMIN') {
    return (
      <ApplyPageGuardState
        message={tApply('applicantAccountOnly')}
        href={`/auditions/${auditionId}`}
        linkLabel={tApply('backToDetailShort')}
        messageClassName="mb-4 text-neutral-600"
      />
    )
  }

  if (audition.hasApplied === true) {
    return (
      <ApplyPageGuardState
        message={tApply('alreadyAppliedHere')}
        href={`/auditions/${auditionId}`}
        linkLabel={tApply('backToDetail')}
        messageClassName="mb-4 text-neutral-800"
      />
    )
  }

  const seriesRound = audition.round ?? 1
  if (seriesRound >= 2 && audition.canApply === false) {
    const msg = applyBlockedDisplayMessage(
      audition.applyBlockedCode,
      tApply('prevRoundBlocked'),
      tApply('failed'),
    )
    return (
      <ApplyPageGuardState
        message={msg}
        href={`/auditions/${auditionId}`}
        linkLabel={tApply('backToDetailShort')}
        messageClassName="mb-2 max-w-md text-neutral-800"
        className="flex min-h-screen flex-col items-center justify-center bg-neutral-50 p-4 text-center"
      />
    )
  }

  return (
    <ApplyPageShell className="min-h-screen bg-neutral-50 px-4 py-6 pb-24">
      <ApplyPageHeader
        auditionId={auditionId}
        title={auditionHeadlineTitle(audition)}
      />

      {payment.choosing && payment.quote.data ? (
        <ApplyPaymentChoice quote={payment.quote.data} method={payment.method} onSelect={payment.select} />
      ) : <ApplyCreditNotice
        applyPolicySnapshot={applyPolicySnapshot}
        applyPolicyError={applyPolicyError}
        creditBalanceAmount={creditBalanceAmount}
        creditGateReady={creditGateReady}
        hasEnoughCredits={hasEnoughCredits}
        errorMessage={undefined}
      />}

      <WithdrawalPolicyNotice auditionId={auditionId} className="my-3" />

      <AuditionApplyForm
        auditionId={auditionId}
        disabled={payment.quote.isLoading || (payment.choosing ? payment.disabled : submitDisabled)}
        meProfile={meProfile}
        meProfileReady={showCreditQueries && meProfileFetched}
        onSubmit={async (payload) => {
          try {
            await applicationApi.submit({ ...payload, ...payment.payload })
          } catch (err: unknown) {
            if (payment.method === 'POINT' && (err as { response?: { status?: number } }).response?.status === 409) {
              void payment.quote.refetch()
              throw new Error(tPoints('priceChanged'))
            }
            throw new Error(
              mapApplySubmitError(err, translateError, {
                alreadyDone: tApply('alreadyDone'),
                failed: tApply('failed'),
              }),
            )
          }
          queryClient.invalidateQueries({ queryKey: ['audition', auditionId] })
          queryClient.invalidateQueries({ queryKey: ['credits', 'balance'] })
          queryClient.invalidateQueries({ queryKey: ['points'] })
          router.push('/my/applications')
        }}
      />
    </ApplyPageShell>
  )
}
