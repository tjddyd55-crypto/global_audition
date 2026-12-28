'use client'

import { useState } from 'react'
import { useTranslations } from 'next-intl'

export function SharePageButton({ title }: { title: string }) {
  const t = useTranslations('share')
  const [hint, setHint] = useState<string | null>(null)

  return (
    <div className="px-4 py-2">
      <button
        type="button"
        className="rounded-lg border border-violet-200 px-3 py-2 text-sm text-violet-700"
        onClick={() => void share(title, setHint, t)}
      >
        {t('sharePage')}
      </button>
      {hint ? <p className="mt-1 text-xs text-neutral-600">{hint}</p> : null}
    </div>
  )
}

async function share(
  title: string,
  setHint: (value: string | null) => void,
  t: (key: string) => string,
) {
  const url = window.location.href
  try {
    if (navigator.share) {
      await navigator.share({ title, url })
      setHint(null)
      return
    }
    await navigator.clipboard.writeText(url)
    setHint(t('copied'))
  } catch {
    setHint(t('shareFailed'))
  }
}
