'use client'

import Link from 'next/link'
import { useParams, useSearchParams } from 'next/navigation'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { authApi } from '@/shared/api/auth'
import { customerPaymentLinkApi } from '@/shared/api/customerPaymentLink'
import {
  CUSTOMER_PAY_LOCALES,
  CUSTOMER_PAY_MESSAGES,
  resolveCustomerPayLocale,
  type CustomerPayLocale,
} from '@/shared/customerPaymentLink/messages'
import { formatCreditsCount } from '@/shared/money/creditsDisplay'

export default function CustomerPaymentLinkPage() {
  const params = useParams<{ token: string }>()
  const token = String(params?.token ?? '')
  const search = useSearchParams()
  const [locale, setLocale] = useState<CustomerPayLocale>('en')
  const t = useMemo(() => CUSTOMER_PAY_MESSAGES[locale], [locale])
  const [view, setView] = useState<Awaited<ReturnType<typeof customerPaymentLinkApi.session>> | null>(null)
  const [methods, setMethods] = useState<Awaited<ReturnType<typeof customerPaymentLinkApi.listMethods>>>([])
  const [packageId, setPackageId] = useState('')
  const [methodKey, setMethodKey] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [orderNo, setOrderNo] = useState<string | null>(null)
  const [paid, setPaid] = useState(false)
  const [busy, setBusy] = useState(false)

  const load = useCallback(async () => {
    const boot = await customerPaymentLinkApi.bootstrap(token)
    if (!authApi.getToken()) {
      setView(boot)
      return
    }
    const session = await customerPaymentLinkApi.session(token)
    setView(session)
    if (session.memberMatches && session.paymentCountry) {
      const nextMethods = await customerPaymentLinkApi.listMethods(session.paymentCountry)
      setMethods(nextMethods)
      setMethodKey(nextMethods[0]?.id ?? '')
    }
    if (session.fixedPackage?.id) setPackageId(session.fixedPackage.id)
    else if (session.packages?.[0]?.id) setPackageId(session.packages[0].id)
  }, [token])

  useEffect(() => {
    const fromQuery = resolveCustomerPayLocale(search?.get('lang'))
    setLocale(fromQuery)
  }, [search])

  useEffect(() => {
    let alive = true
    load()
      .then(() => alive && setError(null))
      .catch(() => alive && setError('LOAD_FAILED'))
    return () => {
      alive = false
    }
  }, [load])

  const blockedMessage = () => {
    if (!view?.featureEnabled) return t.featureOff
    if (view.linkStatus === 'EXPIRED') return t.linkExpired
    if (view.linkStatus === 'REVOKED') return t.linkRevoked
    if (view.linkStatus === 'USED') return t.linkUsed
    if (view.loggedIn && !view.memberMatches) return t.wrongAccount
    return null
  }

  const loginHref = `/login?returnTo=${encodeURIComponent(`/pay/c/${token}?lang=${locale}`)}`

  const onPay = async () => {
    if (!view?.memberMatches || !view.paymentCountry) return
    const method = methods.find((m) => m.id === methodKey)
    if (!method || !packageId) return
    setBusy(true)
    setError(null)
    try {
      const order = await customerPaymentLinkApi.createOrder(token, {
        packageId,
        paymentCountry: view.paymentCountry,
        providerId: method.providerId,
        methodCode: method.methodCode,
        idempotencyKey: `cpl-web-${Date.now()}`,
      })
      const minor = Number(order.chargeAmountMinor ?? 0)
      const confirmed = await customerPaymentLinkApi.confirm(token, order.orderNo, {
        scenario: method.providerId === 'MOCK' ? 'SUCCESS' : 'SUCCESS',
        chargeAmountMinor: minor,
      })
      setOrderNo(confirmed.orderNo)
      setPaid(confirmed.status === 'PAID')
      await load()
    } catch {
      setError('PAY_FAILED')
    } finally {
      setBusy(false)
    }
  }

  const block = blockedMessage()

  return (
    <main
      className="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-8 sm:px-6 md:px-8 lg:max-w-4xl"
      data-testid="customer-pay-page"
    >
      <header className="flex flex-col gap-3 border-b border-gray-200 pb-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <p className="text-sm font-semibold tracking-wide text-indigo-700">GLOBAL AUDITION</p>
          <h1 className="text-2xl font-bold md:text-3xl">{t.title}</h1>
        </div>
        <label className="flex items-center gap-2 text-sm">
          <span>{t.language}</span>
          <select
            className="rounded border border-gray-300 bg-white px-2 py-1"
            value={locale}
            onChange={(e) => setLocale(resolveCustomerPayLocale(e.target.value))}
            data-testid="customer-pay-locale"
          >
            {CUSTOMER_PAY_LOCALES.map((loc) => (
              <option key={loc} value={loc}>
                {loc}
              </option>
            ))}
          </select>
        </label>
      </header>

      {block && (
        <p className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900" role="alert">
          {block}
        </p>
      )}

      {!view?.loggedIn && !block && (
        <section className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
          <p className="text-sm text-gray-700">{t.loginCta}</p>
          <Link
            href={loginHref}
            className="mt-4 inline-flex rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            {t.loginCta}
          </Link>
        </section>
      )}

      {view?.memberMatches && !block && (
        <section
          className="grid gap-4 rounded-xl border border-gray-200 bg-white p-6 shadow-sm md:grid-cols-2"
          data-testid="customer-pay-checkout"
        >
          <div>
            <p className="text-xs uppercase text-gray-500">{t.memberLabel}</p>
            <p className="text-lg font-semibold">{view.memberNickname}</p>
            <p className="mt-3 text-xs uppercase text-gray-500">{t.balanceLabel}</p>
            <p className="text-xl font-bold text-indigo-700">{formatCreditsCount(view.creditBalance ?? 0)}</p>
          </div>
          <div className="flex flex-col gap-3">
            {!view.fixedPackage && (
              <label className="text-sm">
                {t.packagesLabel}
                <select
                  className="mt-1 w-full rounded border px-2 py-2"
                  value={packageId}
                  onChange={(e) => setPackageId(e.target.value)}
                >
                  {(view.packages ?? []).map((pkg) => (
                    <option key={pkg.id} value={pkg.id}>
                      {pkg.name} · {formatCreditsCount(pkg.credits)}
                    </option>
                  ))}
                </select>
              </label>
            )}
            {view.fixedPackage && (
              <p className="text-sm">
                {t.packagesLabel}: {view.fixedPackage.name} · {formatCreditsCount(view.fixedPackage.credits)}
              </p>
            )}
            <label className="text-sm">
              {t.methodsLabel}
              <select
                className="mt-1 w-full rounded border px-2 py-2"
                value={methodKey}
                onChange={(e) => setMethodKey(e.target.value)}
              >
                {methods.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.providerId} · {m.methodCode}
                  </option>
                ))}
              </select>
            </label>
            {methods.length === 0 && <p className="text-sm text-red-700">{t.noMethods}</p>}
            <button
              type="button"
              disabled={busy || methods.length === 0 || !packageId}
              className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              onClick={() => void onPay()}
            >
              {t.payCta}
            </button>
          </div>
        </section>
      )}

      {paid && orderNo && (
        <section className="rounded-xl border border-green-200 bg-green-50 p-4 text-sm">
          <h2 className="font-semibold text-green-900">{t.successTitle}</h2>
          <p className="mt-1 text-green-800">{t.successBody}</p>
          <p className="mt-2">
            {t.receiptOrder}: <span className="font-mono">{orderNo}</span>
          </p>
        </section>
      )}

      {error && (
        <p className="text-sm text-red-700" role="alert">
          {t.failTitle}
        </p>
      )}

      <section className="grid gap-4 text-sm text-gray-700 md:grid-cols-3">
        <div>
          <h2 className="font-semibold">{t.policyTitle}</h2>
          <p>{t.policyBody}</p>
        </div>
        <div>
          <h2 className="font-semibold">{t.refundTitle}</h2>
          <p>{t.refundBody}</p>
        </div>
        <div>
          <h2 className="font-semibold">{t.supportTitle}</h2>
          <p>{t.supportBody}</p>
        </div>
      </section>
    </main>
  )
}