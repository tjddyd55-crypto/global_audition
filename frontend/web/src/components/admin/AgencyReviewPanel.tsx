'use client'

import { useMutation, useQuery } from '@tanstack/react-query'
import { orgAdminApi, orgErrorMessage, type AgencyRow } from '@/shared/api/orgAdmin'
import { approvalActionKo, approvalActorRoleKo, approvalErrorKo, approvalStateKo } from '@/shared/org/agencyApproval'

export type ReviewAction = { action: string; label: string; primary?: boolean; needsReason?: boolean }

/**
 * 기획사 신청 검토 패널(관리자 전용, 한국어). 상세·사업자 서류·승인 이력과 결정 버튼을 보여 준다.
 * 결정 권한은 서버가 판정한다. 버튼은 화면 역할에 맞는 것만 넘긴다.
 */
export function AgencyReviewPanel({
  row,
  actions,
  reason,
  onReasonChange,
  onDecide,
  busy,
}: {
  row: AgencyRow
  actions: ReviewAction[]
  reason: string
  onReasonChange: (value: string) => void
  onDecide: (action: string) => void
  busy?: boolean
}) {
  const history = useQuery({
    queryKey: ['org', 'agency-history', row.id, row.approvalState],
    queryFn: () => orgAdminApi.approvalHistory(row.id),
  })
  const document = useMutation({
    mutationFn: () => orgAdminApi.licenseDocument(row.id),
    onSuccess: (data) => {
      if (data?.url) window.open(data.url, '_blank', 'noopener,noreferrer')
    },
  })
  const docError = document.error ? approvalErrorKo(orgErrorMessage(document.error)) ?? orgErrorMessage(document.error) : null
  return (
    <section className="rounded-lg border bg-white p-4 text-sm" data-testid="agency-review-panel">
      <h2 className="mb-2 text-base font-semibold">{row.displayName}</h2>
      <dl className="grid grid-cols-[8rem_1fr] gap-x-3 gap-y-1">
        <dt className="text-gray-500">국가</dt><dd>{row.countryCode}</dd>
        <dt className="text-gray-500">상태</dt><dd>{approvalStateKo(row.approvalState)}</dd>
        <dt className="text-gray-500">법인명</dt><dd>{row.legalName ?? '—'}</dd>
        <dt className="text-gray-500">사업자등록번호</dt><dd>{row.businessRegistration ?? '—'}</dd>
        <dt className="text-gray-500">대표자·담당자</dt><dd>{row.contactName ?? '—'}</dd>
        <dt className="text-gray-500">연락처</dt><dd>{[row.contactEmail, row.contactPhone].filter(Boolean).join(' · ') || '—'}</dd>
        <dt className="text-gray-500">도시</dt><dd>{row.city ?? '—'}</dd>
        <dt className="text-gray-500">사업자 서류</dt>
        <dd>
          {row.businessLicenseDocumentUrl ? (
            <button type="button" className="underline" onClick={() => document.mutate()} disabled={document.isPending}>
              서류 열기(5분 링크)
            </button>
          ) : '미제출'}
          {docError ? <span className="ml-2 text-red-700">{docError}</span> : null}
        </dd>
      </dl>
      {actions.length > 0 ? (
        <div className="mt-4 grid gap-2">
          <input
            className="rounded border px-3 py-2"
            aria-label="결정 사유"
            placeholder="사유(보완 요청·반려 시 신청자에게 보입니다)"
            value={reason}
            onChange={(e) => onReasonChange(e.target.value)}
          />
          <div className="flex flex-wrap gap-2">
            {actions.map((item) => (
              <button
                key={item.action}
                type="button"
                disabled={busy || (item.needsReason === true && reason.trim().length === 0)}
                className={item.primary ? 'rounded bg-black px-3 py-2 text-white disabled:opacity-50' : 'rounded border px-3 py-2 disabled:opacity-50'}
                onClick={() => onDecide(item.action)}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>
      ) : null}
      <h3 className="mb-1 mt-4 font-semibold">승인 이력</h3>
      {history.isLoading ? <p className="text-gray-500">불러오는 중…</p> : null}
      <ol className="space-y-1" data-testid="agency-approval-history">
        {(history.data ?? []).map((event) => (
          <li key={event.id}>
            {event.createdAt?.slice(0, 16).replace('T', ' ')} · {approvalActionKo(event.action)} · {approvalActorRoleKo(event.actorRole)}
            {event.actorName ? ` ${event.actorName}` : ''} → {approvalStateKo(event.toState)}
            {event.reason ? ` · ${event.reason}` : ''}
          </li>
        ))}
      </ol>
    </section>
  )
}
