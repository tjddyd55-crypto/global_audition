'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { superAdminApi } from '@/shared/api/superAdmin'

export default function IapOpsAdminPage() {
  const qc = useQueryClient()
  const dashboard = useQuery({ queryKey: ['superAdmin', 'iap-dashboard'], queryFn: () => superAdminApi.iapDashboard() })
  const refunds = useQuery({ queryKey: ['superAdmin', 'iap-refunds'], queryFn: () => superAdminApi.iapRefunds() })
  const pending = useQuery({ queryKey: ['superAdmin', 'iap-pending'], queryFn: () => superAdminApi.iapPendingConsumes() })
  const [orderNo, setOrderNo] = useState('')
  const reverify = useMutation({
    mutationFn: () => superAdminApi.iapReverifyOrder(orderNo.trim()),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'iap-pending'] })
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'iap-dashboard'] })
    },
  })

  return (
    <div className="mx-auto max-w-6xl p-6 space-y-8">
      <h1 className="text-2xl font-bold">인앱 결제 운영</h1>
      <p className="text-sm text-slate-600">
        채널 ON/OFF는 결제 공급자 화면에서 `GOOGLE_PLAY` / `APPLE_IAP` 를 조정합니다. LIVE 활성화는 환경변수 승인 없이 불가합니다.
      </p>

      <section className="rounded border p-4 text-sm space-y-2">
        <h2 className="font-semibold">요약</h2>
        {dashboard.isLoading ? <p>불러오는 중…</p> : null}
        {dashboard.data ? (
          <pre className="text-xs bg-slate-50 p-3 overflow-auto">{JSON.stringify(dashboard.data, null, 2)}</pre>
        ) : null}
      </section>

      <section className="space-y-3">
        <h2 className="font-semibold">미처리 consume / finish</h2>
        <table className="w-full text-sm border-collapse">
          <thead>
            <tr className="border-b text-left">
              <th className="py-2">영수증</th>
              <th>채널</th>
              <th>상태</th>
              <th>재시도</th>
            </tr>
          </thead>
          <tbody>
            {(pending.data ?? []).map((row) => (
              <tr key={row.receiptId} className="border-b">
                <td className="py-2 font-mono text-xs">{row.receiptId}</td>
                <td>{row.channel}</td>
                <td>{row.consumeStatus}</td>
                <td>{row.reprocessAttempts}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section className="space-y-2 border rounded p-4">
        <h2 className="font-semibold">주문 재검증</h2>
        <input
          className="border rounded px-2 py-1 w-full max-w-md"
          placeholder="orderNo"
          value={orderNo}
          onChange={(e) => setOrderNo(e.target.value)}
        />
        <button
          type="button"
          className="rounded bg-slate-900 text-white px-4 py-2 text-sm disabled:opacity-50"
          disabled={!orderNo.trim() || reverify.isPending}
          onClick={() => reverify.mutate()}
        >
          재검증 실행
        </button>
        {reverify.data ? (
          <pre className="text-xs bg-slate-50 p-3 overflow-auto">{JSON.stringify(reverify.data, null, 2)}</pre>
        ) : null}
      </section>

      <section className="space-y-2">
        <h2 className="font-semibold">환불 이벤트</h2>
        <table className="w-full text-sm border-collapse">
          <thead>
            <tr className="border-b text-left">
              <th className="py-2">유형</th>
              <th>채널</th>
              <th>회수 크레딧</th>
              <th>미회수</th>
              <th>정산 단계</th>
            </tr>
          </thead>
          <tbody>
            {(refunds.data ?? []).map((row) => (
              <tr key={row.id} className="border-b">
                <td className="py-2">{row.eventType}</td>
                <td>{row.channel}</td>
                <td>{row.creditsRevoked}</td>
                <td>{row.creditsUnrecoverable}</td>
                <td>{row.settlementPhase}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </div>
  )
}