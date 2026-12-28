'use client'

import { useEffect, useState } from 'react'
import { useLocale, useTranslations } from 'next-intl'
import { useMutation, useQuery } from '@tanstack/react-query'
import { useRouter } from '@/i18n.config'
import { useAuthStore } from '@/shared/auth/authStore'
import { referralsApi } from '@/shared/api/referrals'
import { BTN_PRIMARY, BTN_SECONDARY, CARD_BASE } from '@/shared/ui/specClasses'

export default function InvitePage() {
  const t = useTranslations('invite')
  const locale = useLocale()
  const router = useRouter()
  const token = useAuthStore((s) => s.accessToken)
  const [copied, setCopied] = useState(false)

  useEffect(() => {
    useAuthStore.getState().syncFromStorage()
    if (!useAuthStore.getState().accessToken) router.replace('/login?next=/invite')
  }, [router])

  const dashboard = useQuery({
    queryKey: ['referrals', 'dashboard'],
    queryFn: referralsApi.dashboard,
    enabled: !!token,
  })
  const issue = useMutation({ mutationFn: referralsApi.issueCode, onSuccess: () => dashboard.refetch() })
  const code = dashboard.data?.code
  const link = code && typeof window !== 'undefined'
    ? new URL(`/${locale}/register?invite=${encodeURIComponent(code)}`, window.location.origin).href
    : ''

  if (!dashboard.data) {
    return <main className="mx-auto max-w-3xl p-6">{dashboard.isError ? t('loadFailed') : t('loading')}</main>
  }

  return (
    <main className="mx-auto max-w-3xl space-y-4 p-4 sm:p-8">
      <h1 className="text-3xl font-bold">{t('title')}</h1>
      <p className="text-sm text-neutral-600">{t('subtitle')}</p>
      <section className={`${CARD_BASE} space-y-3 p-4`}>
        <p className="text-sm">{t('yourCode')}: <strong>{code}</strong></p>
        <input className="w-full rounded border p-2 text-sm" readOnly value={link} aria-label={t('yourLink')} />
        <div className="flex flex-wrap gap-2">
          <button type="button" className={BTN_PRIMARY} onClick={() => void copy(link, setCopied)}>{copied ? t('copied') : t('copy')}</button>
          <button type="button" className={BTN_SECONDARY} onClick={() => void share(link, t('title'))}>{t('share')}</button>
          <button type="button" className={BTN_SECONDARY} disabled={issue.isPending} onClick={() => issue.mutate()}>{t('refreshCode')}</button>
        </div>
      </section>
      <section className={`${CARD_BASE} space-y-2 p-4`}>
        <p>{t('invitedCount', { n: dashboard.data.invitedCount })}</p>
        <p>{t('rewardedCount', { n: dashboard.data.rewardedCount })}</p>
        <p className="text-sm text-neutral-600">
          {dashboard.data.rewardsEnabled ? t('rewardsOn', { ledger: dashboard.data.ledger }) : t('rewardsOff')}
        </p>
        <ul className="divide-y text-sm">
          {dashboard.data.history.map((row, index) => (
            <li key={`${row.invited_user_id ?? index}`} className="py-2">
              {row.milestone} · {row.amount} {row.ledger}
            </li>
          ))}
        </ul>
      </section>
    </main>
  )
}

async function copy(link: string, setCopied: (value: boolean) => void) {
  await navigator.clipboard.writeText(link)
  setCopied(true)
}

async function share(link: string, title: string) {
  if (navigator.share) await navigator.share({ title, url: link })
  else await navigator.clipboard.writeText(link)
}
