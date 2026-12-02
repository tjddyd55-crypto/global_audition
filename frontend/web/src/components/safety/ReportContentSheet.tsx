'use client'

import { useState } from 'react'
import { useTranslations } from 'next-intl'
import { contentSafetyApi, type ContentReportTarget } from '@/shared/api/contentSafety'
import { REPORT_REASONS } from '@/shared/casting/model'

const UGC_REASONS = [...REPORT_REASONS, 'HATE', 'VIOLENCE'] as const

type Props = {
  targetType: ContentReportTarget
  targetId: string
  onDone?: () => void
}

export function ReportContentSheet({ targetType, targetId, onDone }: Props) {
  const t = useTranslations('safety')
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState<string>(UGC_REASONS[0])
  const [detail, setDetail] = useState('')
  const [block, setBlock] = useState(true)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string | null>(null)

  return (
    <>
      <button type="button" className="text-sm text-red-700 underline" onClick={() => setOpen(true)} data-testid="report-content-open">
        {t('report')}
      </button>
      {open ? (
        <div className="fixed inset-0 z-50 flex items-end justify-center bg-black/40 p-4 sm:items-center" role="dialog">
          <div className="w-full max-w-md rounded-xl bg-white p-4 shadow-lg">
            <h3 className="text-lg font-semibold">{t('report')}</h3>
            <label className="mt-3 block text-sm font-medium">
              {t('reason')}
              <select className="mt-1 w-full rounded border px-2 py-2" value={reason} onChange={(e) => setReason(e.target.value)}>
                {UGC_REASONS.map((r) => (
                  <option key={r} value={r}>
                    {r}
                  </option>
                ))}
              </select>
            </label>
            <label className="mt-2 block text-sm font-medium">
              {t('detail')}
              <textarea className="mt-1 w-full rounded border px-2 py-2" rows={3} value={detail} onChange={(e) => setDetail(e.target.value)} />
            </label>
            <label className="mt-2 flex items-center gap-2 text-sm">
              <input type="checkbox" checked={block} onChange={(e) => setBlock(e.target.checked)} />
              {t('blockUser')}
            </label>
            <div className="mt-4 flex justify-end gap-2">
              <button type="button" className="rounded px-3 py-2 text-sm" onClick={() => setOpen(false)}>
                Cancel
              </button>
              <button
                type="button"
                className="rounded bg-neutral-900 px-3 py-2 text-sm text-white disabled:opacity-50"
                disabled={busy}
                onClick={async () => {
                  setBusy(true)
                  try {
                    await contentSafetyApi.report({ targetType, targetId, reason, detail, blockUser: block })
                    setMessage(t('submitted'))
                    setOpen(false)
                    onDone?.()
                  } finally {
                    setBusy(false)
                  }
                }}
              >
                {t('report')}
              </button>
            </div>
            {message ? <p className="mt-2 text-sm text-green-700">{message}</p> : null}
          </div>
        </div>
      ) : null}
    </>
  )
}