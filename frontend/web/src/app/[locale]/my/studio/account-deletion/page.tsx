'use client'

import * as React from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { useRouter } from '@/i18n.config'
import { accountDeletionApi } from '@/shared/api/accountDeletion'
import { useAuthStore } from '@/shared/auth/authStore'
import { CARD_BASE, INPUT_BASE, TEXT_SUB, TITLE_PAGE } from '@/shared/ui/specClasses'
import { formatCount } from '@/shared/money/currency'

const CONFIRM_PHRASE = 'DELETE'

export default function AccountDeletionPage() {
  const t = useTranslations('accountDeletion')
  const router = useRouter()
  const clearAuth = useAuthStore((s) => s.clearAuth)
  const eligibility = useQuery({
    queryKey: ['me', 'account-deletion', 'eligibility'],
    queryFn: accountDeletionApi.eligibility,
  })
  const [password, setPassword] = React.useState('')
  const [forfeit, setForfeit] = React.useState(false)
  const [confirm, setConfirm] = React.useState('')
  const [error, setError] = React.useState<string | null>(null)

  const remove = useMutation({
    mutationFn: () =>
      accountDeletionApi.delete({
        currentPassword: password,
        agreeCreditForfeit: forfeit,
        confirmPhrase: confirm,
      }),
    onSuccess: () => {
      clearAuth()
      router.replace('/login')
    },
    onError: () => setError(t('failed')),
  })

  const blockers = eligibility.data?.blockers ?? []

  return (
    <div className="flex max-w-2xl flex-col gap-4" data-testid="account-deletion-page">
      <h2 className={TITLE_PAGE}>{t('title')}</h2>
      <p className={TEXT_SUB}>{t('intro')}</p>
      {blockers.length > 0 ? (
        <ul className="list-disc space-y-1 pl-5 text-sm text-amber-800">
          {blockers.map((b) => (
            <li key={b}>{b}</li>
          ))}
        </ul>
      ) : null}
      {eligibility.data?.creditForfeitRequired ? (
        <label className="flex gap-2 text-sm">
          <input type="checkbox" checked={forfeit} onChange={(e) => setForfeit(e.target.checked)} data-testid="forfeit-consent" />
          {t('forfeitCredits', { balance: formatCount(eligibility.data.creditBalance) })}
        </label>
      ) : null}
      <label className="text-sm font-medium">
        {t('password')}
        <input
          className={INPUT_BASE}
          type="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          data-testid="deletion-password"
        />
      </label>
      <label className="text-sm font-medium">
        {t('confirmPhrase', { phrase: CONFIRM_PHRASE })}
        <input className={INPUT_BASE} value={confirm} onChange={(e) => setConfirm(e.target.value)} data-testid="deletion-confirm" />
      </label>
      <p className="text-xs text-neutral-500">{t('policyNote')}</p>
      <button
        type="button"
        disabled={
          !eligibility.data?.allowed ||
          remove.isPending ||
          !password ||
          confirm.toUpperCase() !== CONFIRM_PHRASE ||
          (eligibility.data.creditForfeitRequired && !forfeit)
        }
        className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
        data-testid="deletion-submit"
        onClick={() => {
          setError(null)
          if (!window.confirm(t('finalConfirm'))) return
          remove.mutate()
        }}
      >
        {t('submit')}
      </button>
      {error ? <p className="text-sm text-red-600">{error}</p> : null}
    </div>
  )
}