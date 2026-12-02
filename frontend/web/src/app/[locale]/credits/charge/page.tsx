'use client'

import { useEffect, useState } from 'react'
import { useRouter, Link } from '../../../../i18n.config'
import { authApi } from '@/shared/api/auth'
import { creditsApi, type CreditBalance, type CreditPackageCatalogItem } from '@/shared/api/credits'
import { pointsApi } from '@/shared/api/points'
import { expectedCreditBalance, formatCreditsCount } from '@/shared/money/creditsDisplay'
import {
  BTN_PRIMARY,
  BTN_SECONDARY,
  CARD_BASE,
  PAGE_CONTAINER,
  SECTION_GAP,
  TEXT_SUB,
  TITLE_PAGE,
} from '@/shared/ui/specClasses'
import { formatCurrency } from '@/shared/money/currency'
import { useTranslations } from 'next-intl'

export default function CreditsChargePage() {
  const t = useTranslations('credits')
  const tPay = useTranslations('payments')
  const tCommon = useTranslations('common')
  const router = useRouter()
  const [packages, setPackages] = useState<CreditPackageCatalogItem[]>([])
  const [selectedPackage, setSelectedPackage] = useState<CreditPackageCatalogItem | null>(null)
  const [balance, setBalance] = useState<CreditBalance | null>(null)
  const [pointBalance, setPointBalance] = useState<number | null>(null)
  const [pointError, setPointError] = useState(false)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!authApi.getToken()) {
      router.push('/login')
      return
    }

    let cancelled = false
    ;(async () => {
      setIsLoading(true)
      setError(null)
      try {
        const [list, wallet] = await Promise.all([creditsApi.listPackages(), creditsApi.getBalance()])
        if (cancelled) return
        setPackages(list)
        setBalance(wallet)
      } catch {
        if (!cancelled) {
          setError(t('loadFailed'))
          setPackages([])
        }
      } finally {
        if (!cancelled) setIsLoading(false)
      }
      try {
        const points = await pointsApi.dashboard()
        if (!cancelled) setPointBalance(points.quote.pointBalance)
      } catch {
        if (!cancelled) setPointError(true)
      }
    })()

    return () => {
      cancelled = true
    }
  }, [router, t])

  const goCheckout = () => {
    if (!selectedPackage) return
    router.push(`/credits/checkout?packageId=${encodeURIComponent(selectedPackage.id)}`)
  }

  return (
    <div className="min-h-screen bg-gray-50">
      <div className={`${PAGE_CONTAINER} py-6 ${SECTION_GAP}`}>
        <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <h1 className={TITLE_PAGE}>{t('chargeTitle')}</h1>
          <div className="flex flex-col gap-2 sm:flex-row">
            <Link href="/credits" className={`${BTN_SECONDARY} text-center text-sm`}>
              {t('home')}
            </Link>
          </div>
        </div>

        <p className={TEXT_SUB}>{t('chargeHint')}</p>
        <p className={TEXT_SUB}>{t('webAmountNote')}</p>
        {balance ? (
          <p className="text-sm font-medium text-gray-900">
            {t('currentBalance')}: {formatCreditsCount(balance.balance)} {t('creditUnit')}
            {' · '}
            {t('pointBalance')}: {pointError || pointBalance == null ? '—' : formatCreditsCount(pointBalance)}
          </p>
        ) : null}
        <p className={TEXT_SUB}>{t('supportHint')}</p>

        {error && <p className="text-sm text-red-600">{error}</p>}

        {isLoading ? (
          <p className={TEXT_SUB}>{tCommon('loading')}</p>
        ) : (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            {packages.map((p) => {
              const selected = selectedPackage?.id === p.id
              return (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => setSelectedPackage(p)}
                  className={`${CARD_BASE} text-left transition ring-offset-2 ${
                    selected ? 'border-[#3B82F6] ring-2 ring-[#3B82F6]' : 'border-[#E5E7EB] hover:border-gray-300'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <p className="text-base font-semibold text-gray-900">{p.name}</p>
                    {p.featured ? (
                      <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800">
                        {t('featuredBadge')}
                      </span>
                    ) : null}
                  </div>
                  <p className="mt-2 text-2xl font-bold text-[#3B82F6]">
                    {t('chargedAmount')} {formatCurrency(p.price)} {p.currency ?? 'USD'}
                  </p>
                  <p className={`${TEXT_SUB} mt-2`}>
                    {formatCreditsCount(p.credits)} {t('creditUnit')}
                    {p.bonusCredits > 0 && (
                      <span className="ml-1 font-medium text-green-600">
                        + {formatCreditsCount(p.bonusCredits)}
                      </span>
                    )}
                  </p>
                  <p className="mt-1 text-sm font-semibold text-gray-800">
                    {formatCreditsCount(p.credits + p.bonusCredits)} {t('creditUnit')}
                  </p>
                  {balance ? (
                    <p className="mt-1 text-sm text-gray-700">
                      {t('expectedBalance')}: {formatCreditsCount(expectedCreditBalance(balance.balance, p.credits, p.bonusCredits))}
                    </p>
                  ) : null}
                </button>
              )
            })}
          </div>
        )}

        {!isLoading && packages.length === 0 && !error && (
          <p className={TEXT_SUB}>{t('emptyPackages')}</p>
        )}

        <div className="flex flex-col gap-3 sm:flex-row">
          <button
            type="button"
            disabled={!selectedPackage}
            onClick={goCheckout}
            className={BTN_PRIMARY}
          >
            {tPay('checkout')}
          </button>
          <Link href="/credits/topup" className={BTN_SECONDARY}>
            {tPay('topUp')}
          </Link>
        </div>
      </div>
    </div>
  )
}
