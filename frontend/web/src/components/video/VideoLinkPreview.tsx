'use client'

import { useEffect, useState } from 'react'
import { useTranslations } from 'next-intl'
import { validateVideoLink, type VideoLinkValidation } from '@/shared/api/videoLinks'
import { isValidAuditionVideoLink } from '@/shared/audition/videoLinks'

type Props = {
  value: string
  purpose?: 'AUDITION' | 'CHANNEL'
}

export function VideoLinkPreview({ value, purpose = 'AUDITION' }: Props) {
  const t = useTranslations('video')
  const [result, setResult] = useState<VideoLinkValidation | null>(null)
  const [busy, setBusy] = useState(false)
  const trimmed = value.trim()

  useEffect(() => {
    if (!trimmed || (purpose === 'AUDITION' && !isValidAuditionVideoLink(trimmed))) {
      setResult(null)
      return
    }
    const handle = window.setTimeout(() => {
      setBusy(true)
      void validateVideoLink(trimmed, purpose)
        .then(setResult)
        .catch(() => setResult({
          status: 'UNVERIFIED',
          reason: 'CHECK_FAILED',
          provider: null,
          normalizedUrl: null,
          thumbnailUrl: null,
          title: null,
          durationSeconds: null,
          checkedAt: null,
        }))
        .finally(() => setBusy(false))
    }, 450)
    return () => window.clearTimeout(handle)
  }, [trimmed, purpose])

  if (!trimmed) return null
  return (
    <div className="mt-3 space-y-2 rounded-lg border border-neutral-200 bg-neutral-50 p-3 text-sm">
      {busy ? <p className="text-neutral-600">{t('checkingLink')}</p> : null}
      {result ? <StatusLine result={result} /> : null}
      {result?.thumbnailUrl ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img src={result.thumbnailUrl} alt="" className="aspect-video w-full max-w-sm rounded object-cover" />
      ) : null}
      {result?.title ? <p className="font-medium text-neutral-800">{result.title}</p> : null}
    </div>
  )
}

function StatusLine({ result }: { result: VideoLinkValidation }) {
  const t = useTranslations('video')
  if (result.status === 'VERIFIED') return <p className="text-emerald-700">{t('linkVerified')}</p>
  if (result.status === 'UNAVAILABLE') return <p className="text-red-700">{t('linkUnavailable')}</p>
  if (result.status === 'UNSUPPORTED') return <p className="text-red-700">{t('linkUnsupported')}</p>
  return <p className="text-amber-700">{t('linkUnverified')}</p>
}
