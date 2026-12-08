'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useTranslations } from 'next-intl'
import { apiClient } from '@/shared/api/client'
import { formatCount } from '@/shared/money/currency'

type Preview = { refundEligible: boolean; rail: 'POINT' | 'CREDIT' | 'NONE'; points: number; paidCredits: number; freeCredits: number; deadlineDate: string | null }
type Result = { refunded: boolean; rail: 'POINT' | 'CREDIT' | 'NONE'; points: number; paidCredits: number; freeCredits: number }

const amountLabel = (v: { rail: string; points: number; paidCredits: number; freeCredits: number }) =>
  v.rail === 'POINT' ? `${formatCount(v.points)} P` : v.rail === 'CREDIT' ? `${formatCount(v.paidCredits + v.freeCredits)} C` : ''

/** 지원자 본인 철회. 확인 단계에서 환불 여부(서버 판정)를 분명히 보여 주고 결과를 알린다. */
export function WithdrawApplicationPanel({ applicationId, status }: { applicationId: string; status: string }) {
  const t = useTranslations('withdraw')
  const client = useQueryClient()
  const [confirming, setConfirming] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const preview = useQuery({
    queryKey: ['me', 'applications', applicationId, 'withdrawal'],
    queryFn: async () => (await apiClient.get<Preview>(`/me/applications/${applicationId}/withdrawal`)).data,
    enabled: confirming && status !== 'WITHDRAWN',
  })
  const run = useMutation({
    mutationFn: async () => (await apiClient.post<Result>(`/me/applications/${applicationId}/withdrawal`)).data,
    onSuccess: (r) => {
      setConfirming(false)
      setMessage(r.refunded ? t('doneRefund', { amount: amountLabel(r) }) : t('doneNoRefund'))
      void client.invalidateQueries()
    },
    onError: () => { setConfirming(false); setMessage(t('failed')) },
  })
  if (status === 'WITHDRAWN') {
    return <p className="text-sm text-gray-600" data-testid="withdrawn-note">{message ?? t('withdrawnNote')}</p>
  }
  const p = preview.data
  return (
    <div className="flex flex-col gap-2" data-testid="withdraw-panel">
      {message ? <p role="status" className="text-sm text-gray-700">{message}</p> : null}
      {!confirming ? (
        <button type="button" className="self-start rounded-lg border border-red-200 px-3 py-2 text-sm text-red-700" onClick={() => { setMessage(null); setConfirming(true) }}>
          {t('action')}
        </button>
      ) : (
        <div role="dialog" aria-label={t('confirmTitle')} className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm">
          <p className="font-semibold text-gray-900">{t('confirmTitle')}</p>
          {p ? (
            <p className="mt-1 text-gray-800" data-testid="withdraw-confirm-copy">
              {p.refundEligible ? t('confirmRefund', { deadline: p.deadlineDate ?? '—', amount: amountLabel(p) }) : t('confirmNoRefund', { deadline: p.deadlineDate ?? '—' })}
            </p>
          ) : preview.isError ? <p className="mt-1 text-red-700">{t('failed')}</p> : <p className="mt-1 text-gray-500">…</p>}
          <div className="mt-3 flex gap-2">
            <button type="button" className="rounded-lg border bg-white px-3 py-2" onClick={() => setConfirming(false)}>{t('cancel')}</button>
            <button type="button" disabled={!p || run.isPending} className="rounded-lg bg-red-600 px-3 py-2 font-semibold text-white disabled:opacity-50" onClick={() => run.mutate()}>{t('confirm')}</button>
          </div>
        </div>
      )}
    </div>
  )
}
