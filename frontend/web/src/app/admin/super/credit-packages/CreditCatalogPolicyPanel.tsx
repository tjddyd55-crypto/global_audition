'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { AdminCard } from '@/components/admin/AdminCard'
import { superAdminApi } from '@/shared/api/superAdmin'

export function CreditCatalogPolicyPanel() {
  const qc = useQueryClient()
  const policy = useQuery({ queryKey: ['superAdmin', 'credit-purchase-policy'], queryFn: () => superAdminApi.creditPurchasePolicy() })
  const fees = useQuery({ queryKey: ['superAdmin', 'store-fee-policies'], queryFn: () => superAdminApi.storeFeePolicies() })
  const [minCredits, setMinCredits] = useState('5')
  const [ttlHours, setTtlHours] = useState('72')
  const [message, setMessage] = useState<string | null>(null)

  const savePolicy = useMutation({
    mutationFn: () => superAdminApi.updateCreditPurchasePolicy({
      minCreditPurchase: Number(minCredits),
      customerPaymentLinkTtlHours: Number(ttlHours),
    }),
    onSuccess: async () => {
      setMessage('최소 구매·링크 유효 시간을 저장했습니다. 기존 잔액과 오디션 지원비는 바꾸지 않습니다.')
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'credit-purchase-policy'] })
    },
  })

  const reconcile = useMutation({
    mutationFn: () => superAdminApi.reconcileCreditCatalog(),
    onSuccess: async (result) => {
      setMessage(`카탈로그 정리: 추가 ${result.inserted}, 기존 연결 ${result.reconciled}, 판매 중지 ${result.deactivated}. 결제 이력은 삭제하지 않습니다.`)
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'credit-packages'] })
    },
  })

  const loadedMin = policy.data?.minCreditPurchase
  const loadedTtl = policy.data?.customerPaymentLinkTtlHours

  return (
    <AdminCard title="구매 정책 · 스토어 수수료 계획">
      <p className="mb-3 text-sm text-gray-600">
        최소 구매 수량은 오디션 지원비와 별개입니다. 스토어 수수료율은 계획 값이며, 확정해도 스토어 가격이나 정산 수수료를 바꾸지 않습니다.
        15% 프로그램은 확인되기 전까지 UNCONFIRMED 로 둡니다.
      </p>
      {policy.data ? (
        <p className="mb-3 text-sm">
          현재 최소 {loadedMin} 크레딧 · 개인 결제 링크 기본 {loadedTtl}시간
          {policy.data.updatedBy ? ` · 마지막 변경 ${policy.data.updatedBy}` : ''}
        </p>
      ) : null}
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <label className="text-sm">
          최소 구매 크레딧
          <input className="mt-1 block rounded border px-2 py-1" value={minCredits} onChange={(e) => setMinCredits(e.target.value)} />
        </label>
        <label className="text-sm">
          링크 기본 유효 시간
          <input className="mt-1 block rounded border px-2 py-1" value={ttlHours} onChange={(e) => setTtlHours(e.target.value)} />
        </label>
        <button type="button" className="rounded bg-slate-900 px-3 py-2 text-sm text-white" onClick={() => savePolicy.mutate()}>
          정책 저장
        </button>
        <button type="button" className="rounded border px-3 py-2 text-sm" onClick={() => reconcile.mutate()}>
          기본 6상품 정리(멱등)
        </button>
      </div>
      <p className="mb-2 text-xs text-gray-500">
        운영에서도 같은 API 입니다. 슈퍼관리자로 POST /api/admin/credit-packages/reconcile-catalog 를 호출하면
        크레딧 수량이 같은 기존 상품(예: 10 Credits)을 credits_010 으로 연결하고, 없으면 새로 만듭니다. 재실행해도 중복을 만들지 않습니다.
      </p>
      <ul className="space-y-2 text-sm">
        {(fees.data ?? []).map((row) => (
          <FeeRow key={row.platform} platform={row.platform} rate={row.feeRateBps} status={row.programStatus} />
        ))}
      </ul>
      {message ? <p className="mt-3 text-sm text-emerald-700">{message}</p> : null}
      {savePolicy.isError || reconcile.isError ? <p className="mt-2 text-sm text-red-700">저장 또는 정리에 실패했습니다.</p> : null}
    </AdminCard>
  )
}

function FeeRow({ platform, rate, status }: { platform: string; rate: number | null; status: string }) {
  const qc = useQueryClient()
  const [bps, setBps] = useState(rate == null ? '' : String(rate))
  const [programStatus, setProgramStatus] = useState(status)
  const save = useMutation({
    mutationFn: () => superAdminApi.updateStoreFeePolicy(platform, {
      feeRateBps: bps.trim() === '' ? null : Number(bps),
      programStatus,
      notes: '관리자 입력. 정산 수수료로 사용하지 않음.',
    }),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'store-fee-policies'] })
    },
  })
  return (
    <li className="flex flex-wrap items-center gap-2 rounded border p-2">
      <span className="w-20 font-medium">{platform}</span>
      <span className="text-xs text-gray-500">현재 {status}{rate == null ? ' · 요율 없음' : ` · ${rate} bps`}</span>
      <input className="w-24 rounded border px-2 py-1" placeholder="bps" value={bps} onChange={(e) => setBps(e.target.value)} />
      <select className="rounded border px-2 py-1" value={programStatus} onChange={(e) => setProgramStatus(e.target.value)}>
        <option value="UNCONFIRMED">미확정</option>
        <option value="CONFIRMED">확정</option>
      </select>
      <button type="button" className="rounded border px-2 py-1" onClick={() => save.mutate()}>수수료 계획 저장</button>
      <span className="text-xs text-amber-800">스토어 가격·정산 수수료에 반영되지 않습니다.</span>
    </li>
  )
}
