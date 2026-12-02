'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { adminKo } from '@/app/admin/org/copy'
import { AgencyReviewPanel, type ReviewAction } from '@/components/admin/AgencyReviewPanel'
import { orgAdminApi, orgErrorMessage } from '@/shared/api/orgAdmin'
import { approvalErrorKo, approvalStateKo, isOpenApprovalState } from '@/shared/org/agencyApproval'
import { AGENCY_APPROVAL_SUCCESS_NOTICE } from './approvalNotice'

const FILTERS = [
  { value: 'OPEN', label: '결정 대기(전체 국가)' },
  { value: 'APPROVED', label: '승인' },
  { value: 'REJECTED', label: '반려' },
  { value: 'SUSPENDED', label: '정지' },
  { value: 'ALL', label: '전체' },
] as const

/** 본사가 어느 단계에서든 덮어쓸 수 있는 결정. 서버가 상태별 허용 여부를 다시 판정한다. */
function hqActions(state: string): ReviewAction[] {
  if (isOpenApprovalState(state)) {
    return [
      { action: 'HQ_APPROVE', label: '본사 승인', primary: true },
      { action: 'HQ_REJECT', label: '본사 반려', needsReason: true },
    ]
  }
  if (state === 'APPROVED') {
    return [
      { action: 'SUSPEND', label: '정지', needsReason: true },
      { action: 'HQ_REJECT', label: '승인 취소(반려)', needsReason: true },
    ]
  }
  if (state === 'REJECTED' || state === 'SUSPENDED') {
    return [{ action: 'HQ_APPROVE', label: state === 'SUSPENDED' ? '정지 해제(승인)' : '반려 취소(승인)', primary: true }]
  }
  return []
}

export default function AgenciesPage() {
  const qc = useQueryClient()
  const [filter, setFilter] = useState<string>('OPEN')
  const [country, setCountry] = useState('')
  const [selectedId, setSelectedId] = useState('')
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const queue = useQuery({
    queryKey: ['org', 'review-queue', filter],
    queryFn: () => orgAdminApi.reviewQueue(filter === 'OPEN' ? undefined : [filter]),
  })
  const code = country.trim().toUpperCase()
  const rows = (queue.data ?? []).filter((row) => code.length === 0 || row.countryCode === code)
  const selected = rows.find((row) => row.id === selectedId) ?? (queue.data ?? []).find((row) => row.id === selectedId) ?? null
  const decide = useMutation({
    mutationFn: (input: { id: string; action: string }) => {
      setNotice(null)
      setError(null)
      return orgAdminApi.decide(input.id, input.action, reason.trim() || '본사 화면')
    },
    onSuccess: async () => {
      setError(null)
      setReason('')
      setNotice(AGENCY_APPROVAL_SUCCESS_NOTICE)
      await qc.invalidateQueries({ queryKey: ['org', 'review-queue'] })
      await qc.invalidateQueries({ queryKey: ['org', 'agencies'] })
    },
    onError: (err) => {
      setNotice(null)
      setError(approvalErrorKo(orgErrorMessage(err)) ?? orgErrorMessage(err))
    },
  })

  return (
    <div>
      <h1 className="mb-2 text-xl font-semibold">{adminKo.agencies}</h1>
      <p className="mb-4 text-sm text-gray-600">
        {adminKo.approval}. 기본적으로 각 나라 국가 관리자가 승인합니다. 본사는 국가와 단계에 관계없이 승인·반려·정지로 덮어쓸 수 있습니다.
      </p>
      <div className="mb-4 flex flex-wrap gap-2">
        <select className="rounded border px-3 py-2" aria-label="상태" value={filter} onChange={(e) => { setFilter(e.target.value); setSelectedId('') }}>
          {FILTERS.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
        </select>
        <input
          className="rounded border px-3 py-2"
          placeholder="국가 코드(선택)"
          aria-label="기획사 국가"
          value={country}
          onChange={(e) => setCountry(e.target.value.toUpperCase())}
        />
      </div>
      {notice ? <p className="mb-4 text-sm text-green-700" role="status">{notice}</p> : null}
      {error ? <p className="mb-4 text-sm text-red-700" role="alert">{error}</p> : null}
      {queue.isLoading ? <p className="text-sm text-gray-500">불러오는 중…</p> : null}
      {queue.isSuccess && rows.length === 0 ? <p className="text-sm text-gray-500">해당하는 신청이 없습니다.</p> : null}
      <table className="w-full text-sm" data-testid="hq-agency-queue">
        <thead>
          <tr className="border-b text-left">
            <th className="py-2">국가</th>
            <th>이름</th>
            <th>사업자번호</th>
            <th>서류</th>
            <th>상태</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.id} className="border-b">
              <td className="py-2">{row.countryCode}</td>
              <td>{row.displayName}</td>
              <td>{row.businessRegistration ?? '—'}</td>
              <td>{row.businessLicenseDocumentUrl ? '제출' : '미제출'}</td>
              <td>{approvalStateKo(row.approvalState)}</td>
              <td>
                <button type="button" className="underline" onClick={() => { setSelectedId(row.id); setReason(''); setError(null) }}>
                  검토
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {selected ? (
        <div className="mt-4 max-w-2xl">
          <AgencyReviewPanel
            row={selected}
            actions={hqActions(selected.approvalState)}
            reason={reason}
            onReasonChange={setReason}
            onDecide={(action) => decide.mutate({ id: selected.id, action })}
            busy={decide.isPending}
          />
        </div>
      ) : null}
    </div>
  )
}
