'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { apiClient } from '@/shared/api/client'

type Policy = {
  enabled: boolean
  ledger: string
  rewardAmount: number
  perUserCap: number
  milestone: string
}

export default function ReferralPolicyPage() {
  const qc = useQueryClient()
  const query = useQuery({
    queryKey: ['superAdmin', 'referral-policy'],
    queryFn: async () => (await apiClient.get<Policy>('/admin/referral-policy')).data,
  })
  const [draft, setDraft] = useState<Policy | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (query.data) setDraft(query.data)
  }, [query.data])

  const save = useMutation({
    mutationFn: async (body: Policy) => (await apiClient.patch<Policy>('/admin/referral-policy', body)).data,
    onSuccess: () => {
      setError(null)
      void qc.invalidateQueries({ queryKey: ['superAdmin', 'referral-policy'] })
    },
    onError: () => setError('저장에 실패했습니다.'),
  })

  if (!draft) return <main className="p-6">{query.isError ? '불러오지 못했습니다.' : '불러오는 중…'}</main>

  return (
    <main className="mx-auto max-w-2xl space-y-4 p-6">
      <h1 className="text-2xl font-bold">추천 보상 정책</h1>
      <p className="text-sm text-gray-600">기본값은 비활성입니다. 켜기 전에 지급 원장과 1인 상한을 확인하세요.</p>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" checked={draft.enabled} onChange={(e) => setDraft({ ...draft, enabled: e.target.checked })} />
        추천 보상 사용
      </label>
      <label className="block text-sm">
        지급 원장
        <select className="mt-1 w-full rounded border p-2" value={draft.ledger} onChange={(e) => setDraft({ ...draft, ledger: e.target.value })}>
          <option value="POINTS">포인트</option>
          <option value="CREDITS">크레딧</option>
        </select>
      </label>
      <label className="block text-sm">
        보상 수량
        <input className="mt-1 w-full rounded border p-2" type="number" value={draft.rewardAmount} onChange={(e) => setDraft({ ...draft, rewardAmount: Number(e.target.value) })} />
      </label>
      <label className="block text-sm">
        추천인 1인 지급 상한
        <input className="mt-1 w-full rounded border p-2" type="number" value={draft.perUserCap} onChange={(e) => setDraft({ ...draft, perUserCap: Number(e.target.value) })} />
      </label>
      <label className="block text-sm">
        지급 시점
        <select className="mt-1 w-full rounded border p-2" value={draft.milestone} onChange={(e) => setDraft({ ...draft, milestone: e.target.value })}>
          <option value="QUALIFIED_SIGNUP">자격 확인된 가입</option>
          <option value="FIRST_APPLICATION">첫 오디션 지원</option>
        </select>
      </label>
      {error ? <p className="text-sm text-red-600">{error}</p> : null}
      <button type="button" className="rounded bg-violet-600 px-4 py-2 text-white" disabled={save.isPending} onClick={() => save.mutate(draft)}>
        저장
      </button>
    </main>
  )
}
