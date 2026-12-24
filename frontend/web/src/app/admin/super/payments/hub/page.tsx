'use client'

import Link from 'next/link'
import { useQuery } from '@tanstack/react-query'
import { superAdminApi, type IapSettlementFactRow } from '@/shared/api/superAdmin'
import { count, envLabel, money } from '../desk'

const LINKS = [
  { href: '/admin/super/payments/settings', label: '결제 설정 (Toss/PayPal)' },
  { href: '/admin/super/payments/providers', label: '결제 공급자 TEST/LIVE' },
  { href: '/admin/super/credit-packages', label: '크레딧 상품·가격·최소 구매 (기존 패키지)' },
  { href: '/admin/super/payments/iap-products', label: '인앱 상품 매핑 (스토어 SKU ↔ 내부 패키지)' },
  { href: '/admin/super/payments/iap-ops', label: '인앱 운영 (미처리·재검증·환불)' },
  { href: '/admin/super/payment-orders', label: '결제 주문' },
  { href: '/admin/super/payments/transactions', label: '결제 거래' },
  { href: '/admin/super/payments/refunds', label: '환불 관리' },
  { href: '/admin/super/payments/webhooks', label: '웹훅' },
  { href: '/admin/super/payments/errors', label: '결제 오류' },
] as const

export default function PaymentHubPage() {
  const dashboard = useQuery({ queryKey: ['superAdmin', 'iap-dashboard'], queryFn: () => superAdminApi.iapDashboard() })
  const facts = useQuery({
    queryKey: ['superAdmin', 'iap-settlement-facts'],
    queryFn: () => superAdminApi.iapSettlementFacts(30),
  })

  const providers = (dashboard.data?.providers as { id: string; enabled: boolean; environment: string }[] | undefined) ?? []

  return (
    <div className="mx-auto max-w-6xl space-y-8 p-6">
      <header className="space-y-2">
        <h1 className="text-2xl font-bold">결제 통합 관리</h1>
        <p className="text-sm text-slate-600">
          TOSS · PAYPAL · GOOGLE_PLAY · APPLE_IAP 채널을 한곳에서 점검합니다. 스토어 청구 가격은 Google Play /
          App Store 콘솔이 authoritative이며, 아래 내부 USD·크레딧 수량은 서버 매핑·패키지 정의입니다(관리자 입력이 스토어
          가격을 바꾸지 않습니다).
        </p>
      </header>

      <section className="grid gap-3 sm:grid-cols-2">
        {LINKS.map((item) => (
          <Link key={item.href} href={item.href} className="rounded border px-4 py-3 text-sm font-medium hover:bg-slate-50">
            {item.label}
          </Link>
        ))}
      </section>

      <section className="rounded border p-4 text-sm">
        <h2 className="mb-2 font-semibold">스토어 채널 상태</h2>
        {dashboard.isLoading ? <p>불러오는 중…</p> : null}
        <ul className="space-y-1">
          {providers.map((row) => (
            <li key={row.id}>
              {row.id} · 사용 {row.enabled ? 'ON' : 'OFF'} · 환경 {envLabel(row.environment)}
            </li>
          ))}
        </ul>
        {dashboard.data ? (
          <p className="mt-3 text-slate-600">
            미처리 consume {String(dashboard.data.pendingConsume)} · 실패 consume {String(dashboard.data.failedConsume)} ·
            환불 이벤트 {String(dashboard.data.refundEvents)} · 정산 팩트 {String(dashboard.data.settlementFacts)}
          </p>
        ) : null}
      </section>

      <section className="space-y-2">
        <h2 className="font-semibold">IAP 정산 팩트 (최근)</h2>
        <p className="text-xs text-slate-600">
          총 결제(USD minor)·지급/사용 CREDIT·스토어 수수료/세금·환불·순수익을 표시합니다. 본사/국가 몫은 해당 국가의
          활성 계약 비율을 따르며, 계약이 없거나 비율이 비어 있으면 비워 둡니다. TEST 주문은 운영 확인용으로만 남기고
          실제 매출 합계에는 넣지 않습니다. 수수료율은 고정 15/30%가 아니라 스토어 정산 입력(STORE_REPORT) 시 반영됩니다.
        </p>
        {facts.isLoading ? <p className="text-sm">불러오는 중…</p> : null}
        <div className="overflow-x-auto">
          <table className="w-full min-w-[720px] border-collapse text-xs">
            <thead>
              <tr className="border-b text-left">
                <th className="py-1 pr-2">주문</th>
                <th className="py-1 pr-2">채널</th>
                <th className="py-1 pr-2">환경</th>
                <th className="py-1 pr-2">결제액</th>
                <th className="py-1 pr-2">지급/사용 C</th>
                <th className="py-1 pr-2">수수료/세금</th>
                <th className="py-1 pr-2">환불</th>
                <th className="py-1 pr-2">순/본사/국가</th>
                <th className="py-1 pr-2">단계</th>
              </tr>
            </thead>
            <tbody>
              {(facts.data ?? []).map((row: IapSettlementFactRow) => (
                <tr key={row.id} className="border-b align-top">
                  <td className="py-1 pr-2 font-mono">{row.order_no ?? '—'}</td>
                  <td className="py-1 pr-2">{row.channel}</td>
                  <td className="py-1 pr-2">{envLabel(row.environment)}</td>
                  <td className="py-1 pr-2">{money(row.charge_amount_minor, row.charge_currency ?? 'USD')}</td>
                  <td className="py-1 pr-2">
                    {count(row.credits_issued)} / {count(row.credits_used)}
                  </td>
                  <td className="py-1 pr-2">
                    {money(row.store_fee_minor, row.charge_currency ?? 'USD')} · {money(row.tax_minor, row.charge_currency ?? 'USD')}
                    {row.fee_source ? ` (${row.fee_source})` : ''}
                  </td>
                  <td className="py-1 pr-2">{money(row.refund_minor, row.charge_currency ?? 'USD')}</td>
                  <td className="py-1 pr-2">
                    {money(row.net_proceeds_minor, row.charge_currency ?? 'USD')} · {money(row.hq_share_minor, 'USD')} ·{' '}
                    {money(row.country_share_minor, 'USD')}
                  </td>
                  <td className="py-1 pr-2">{row.phase}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {facts.data?.length === 0 ? <p className="text-sm text-slate-600">정산 팩트 없음</p> : null}
      </section>
    </div>
  )
}