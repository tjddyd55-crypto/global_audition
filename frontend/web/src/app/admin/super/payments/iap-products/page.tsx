'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { superAdminApi, type IapProductAdminRow } from '@/shared/api/superAdmin'

export default function IapProductsAdminPage() {
  const qc = useQueryClient()
  const products = useQuery({ queryKey: ['superAdmin', 'iap-products'], queryFn: () => superAdminApi.listIapProducts() })
  const connection = useQuery({ queryKey: ['superAdmin', 'iap-connection'], queryFn: () => superAdminApi.iapStoreConnection() })
  const [draft, setDraft] = useState<IapProductAdminRow | null>(null)

  const save = useMutation({
    mutationFn: () => {
      if (!draft) return Promise.reject(new Error('draft 없음'))
      return superAdminApi.upsertIapProduct({
        creditPackageId: draft.creditPackageId,
        googleProductId: draft.googleProductId ?? undefined,
        appleProductId: draft.appleProductId ?? undefined,
        googleEnabled: draft.googleEnabled,
        appleEnabled: draft.appleEnabled,
        sortOrder: draft.sortOrder,
        active: draft.active,
        notes: draft.notes ?? undefined,
      })
    },
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['superAdmin', 'iap-products'] })
      setDraft(null)
    },
  })

  return (
    <div className="mx-auto max-w-5xl p-6 space-y-6">
      <h1 className="text-2xl font-bold">인앱 상품 매핑</h1>
      <p className="text-sm text-slate-600">
        스토어에 등록된 실제 상품 ID와 내부 credit_packages 를 연결합니다. 관리자 화면의 USD·목표 가격·기록 가격은 스토어 가격을 바꾸지 않습니다.
        판매를 켜려면 등록 상태가 REGISTERED 여야 하며, 15% 수수료는 확정되기 전까지 정산에 쓰지 않습니다.
      </p>
      <div className="rounded border p-4 text-sm">
        Google Play API: {connection.data?.googleConfigured ? '구성됨' : '미구성'} · Apple App Store API:{' '}
        {connection.data?.appleConfigured ? '구성됨' : '미구성'}
      </div>
      {products.isLoading ? <p>불러오는 중…</p> : null}
      <table className="w-full text-sm border-collapse">
        <thead>
          <tr className="border-b text-left">
            <th className="py-2 pr-2">패키지 ID</th>
            <th className="py-2 pr-2">Google</th>
            <th className="py-2 pr-2">Apple</th>
            <th className="py-2 pr-2">활성</th>
            <th className="py-2">정렬</th>
          </tr>
        </thead>
        <tbody>
          {(products.data ?? []).map((row) => (
            <tr key={row.id ?? row.creditPackageId} className="border-b">
              <td className="py-2 pr-2 font-mono text-xs">{row.creditPackageId}</td>
              <td className="py-2 pr-2">
                {row.googleProductId ?? '—'} ({row.googleEnabled ? 'ON' : 'OFF'})
              </td>
              <td className="py-2 pr-2">
                {row.appleProductId ?? '—'} ({row.appleEnabled ? 'ON' : 'OFF'})
              </td>
              <td className="py-2 pr-2">{row.active ? 'Y' : 'N'}</td>
              <td className="py-2">{row.sortOrder}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <section className="space-y-3 border rounded p-4">
        <h2 className="font-semibold">매핑 저장</h2>
        <input
          className="w-full border rounded px-2 py-1"
          placeholder="creditPackageId (UUID)"
          value={draft?.creditPackageId ?? ''}
          onChange={(e) =>
            setDraft((prev) => ({
              ...(prev ?? emptyDraft()),
              creditPackageId: e.target.value.trim(),
            }))
          }
        />
        <MotionRow
          label="Google product ID"
          value={draft?.googleProductId ?? ''}
          onChange={(googleProductId: string) => setDraft((p) => ({ ...(p ?? emptyDraft()), googleProductId }))}
        />
        <MotionRow
          label="Apple product ID"
          value={draft?.appleProductId ?? ''}
          onChange={(appleProductId: string) => setDraft((p) => ({ ...(p ?? emptyDraft()), appleProductId }))}
        />
        <label className="flex items-center gap-2 text-sm">
          <input
            type="checkbox"
            checked={draft?.googleEnabled ?? false}
            onChange={(e) => setDraft((p) => ({ ...(p ?? emptyDraft()), googleEnabled: e.target.checked }))}
          />
          Google 판매
        </label>
        <label className="flex items-center gap-2 text-sm">
          <input
            type="checkbox"
            checked={draft?.appleEnabled ?? false}
            onChange={(e) => setDraft((p) => ({ ...(p ?? emptyDraft()), appleEnabled: e.target.checked }))}
          />
          Apple 판매
        </label>
        <button
          type="button"
          className="rounded bg-slate-900 text-white px-4 py-2 text-sm disabled:opacity-50"
          disabled={!draft?.creditPackageId || save.isPending}
          onClick={() => save.mutate()}
        >
          저장
        </button>
        {save.error ? <p className="text-red-600 text-sm">저장 실패</p> : null}
      </section>
    </div>
  )
}

function emptyDraft(): IapProductAdminRow {
  return {
    id: null,
    creditPackageId: '',
    googleEnabled: false,
    appleEnabled: false,
    sortOrder: 0,
    active: true,
  }
}

function MotionRow({
  label,
  value,
  onChange,
}: {
  label: string
  value: string
  onChange: (value: string) => void
}) {
  return (
    <input
      className="w-full border rounded px-2 py-1"
      placeholder={label}
      value={value}
      onChange={(e) => onChange(e.target.value)}
    />
  )
}