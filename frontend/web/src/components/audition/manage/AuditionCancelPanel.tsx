'use client'

import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { toast } from 'sonner'
import { auditionApi } from '@/shared/api/auditions'
import type { AuditionCancelPreview } from '@/shared/api/auditions/manage'

type Props = {
  auditionId: string
  auditionStatus?: string | null
  queryKeyPrefix?: string
}

export default function AuditionCancelPanel({ auditionId, auditionStatus, queryKeyPrefix = 'audition-manage' }: Props) {
  const t = useTranslations('agency')
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const status = (auditionStatus ?? 'OPEN').toUpperCase()
  const cancelled = status === 'CANCELLED'

  const preview = useQuery({
    queryKey: ['audition-cancel-preview', auditionId],
    queryFn: () => auditionApi.previewAuditionCancel(auditionId),
    enabled: open && !cancelled,
  })

  const cancelMutation = useMutation({
    mutationFn: () => auditionApi.cancelAudition(auditionId, reason.trim()),
    onSuccess: () => {
      toast.success(t('cancelDone'))
      setOpen(false)
      setReason('')
      void queryClient.invalidateQueries({ queryKey: [queryKeyPrefix, auditionId] })
    },
    onError: () => toast.error(t('cancelFailed')),
  })

  if (cancelled) {
    return (
      <section className="mx-auto mb-6 max-w-5xl rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
        {t('cancelAlready')}
      </section>
    )
  }

  const p: AuditionCancelPreview | undefined = preview.data

  return (
    <section className="mx-auto mb-6 max-w-5xl rounded-xl border border-red-200 bg-red-50/60 px-4 py-4">
      <h2 className="text-base font-semibold text-red-900">{t('cancelAuditionTitle')}</h2>
      <p className="mt-1 text-sm text-red-800">{t('cancelAuditionHint')}</p>
      {!open ? (
        <button
          type="button"
          className="mt-3 rounded-lg border border-red-300 bg-white px-4 py-2 text-sm font-medium text-red-800 hover:bg-red-100"
          onClick={() => setOpen(true)}
        >
          {t('cancelOpenPreview')}
        </button>
      ) : (
        <div className="mt-4 flex flex-col gap-3 rounded-lg border border-red-100 bg-white p-4">
          {preview.isLoading ? <p className="text-sm text-gray-600">{t('cancelPreviewLoading')}</p> : null}
          {preview.isError ? <p className="text-sm text-red-600">{t('cancelPreviewFailed')}</p> : null}
          {p ? (
            <ul className="grid gap-1 text-sm text-gray-800 sm:grid-cols-2">
              <li>{t('cancelPreviewTotal', { n: p.totalApplications })}</li>
              <li>{t('cancelPreviewTargets', { n: p.refundTargets })}</li>
              <li>{t('cancelPreviewPaidCredits', { n: p.paidCredits })}</li>
              <li>{t('cancelPreviewFreeCredits', { n: p.freeCredits })}</li>
              <li>{t('cancelPreviewPoints', { n: p.points })}</li>
              <li>{t('cancelPreviewSettlement', { n: p.settlementAdjustmentUsd })}</li>
            </ul>
          ) : null}
          <label className="text-sm font-medium text-gray-900">
            {t('cancelReasonLabel')}
            <textarea
              className="mt-1 w-full rounded-lg border p-2 text-sm"
              rows={3}
              maxLength={2000}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder={t('cancelReasonPlaceholder')}
            />
          </label>
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              disabled={reason.trim().length < 3 || cancelMutation.isPending}
              className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-40"
              onClick={() => {
                if (confirm(t('cancelConfirm'))) cancelMutation.mutate()
              }}
            >
              {t('cancelExecute')}
            </button>
            <button
              type="button"
              className="rounded-lg border px-4 py-2 text-sm"
              onClick={() => {
                setOpen(false)
                setReason('')
              }}
            >
              {t('cancelClosePreview')}
            </button>
          </div>
        </div>
      )}
    </section>
  )
}