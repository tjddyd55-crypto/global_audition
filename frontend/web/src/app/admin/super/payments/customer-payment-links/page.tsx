'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { superAdminApi } from '@/shared/api/superAdmin'
import { formatCreditsCount } from '@/shared/money/creditsDisplay'
import { adminError } from '../desk'
import { formatCount } from '@/shared/money/currency'

const copy = async (text: string) => {
  await navigator.clipboard.writeText(text)
}

export default function CustomerPaymentLinksAdminPage() {
  const qc = useQueryClient()
  const [q, setQ] = useState('')
  const [member, setMember] = useState<Record<string, unknown> | null>(null)
  const [packageId, setPackageId] = useState('')
  const [allowChoice, setAllowChoice] = useState(false)
  const [reason, setReason] = useState('')
  const [ticket, setTicket] = useState('')
  const [validHours, setValidHours] = useState(72)
  const [maxPay, setMaxPay] = useState(1)
  const [issued, setIssued] = useState<Record<string, unknown> | null>(null)
  const [msg, setMsg] = useState<string | null>(null)

  const feature = useQuery({
    queryKey: ['superAdmin', 'cpl-feature'],
    queryFn: () => superAdminApi.customerPaymentLinkFeature(),
  })
  const packages = useQuery({
    queryKey: ['superAdmin', 'credit-packages'],
    queryFn: () => superAdminApi.listCreditPackages(),
  })
  const history = useQuery({
    queryKey: ['superAdmin', 'cpl-history'],
    queryFn: () => superAdminApi.listCustomerPaymentLinkHistory(),
  })

  const lookup = useMutation({
    mutationFn: () => superAdminApi.lookupCustomerPaymentMember(q.trim()),
    onSuccess: (row) => {
      setMember(row)
      setMsg(null)
    },
    onError: (err) => setMsg(adminError(err)),
  })

  const toggleDb = useMutation({
    mutationFn: (enabled: boolean) => superAdminApi.patchCustomerPaymentLinkFeature(enabled),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ['superAdmin', 'cpl-feature'] }),
  })

  const issue = useMutation({
    mutationFn: () =>
      superAdminApi.issueCustomerPaymentLink({
        targetUserId: String(member?.userId),
        packageId: allowChoice ? null : packageId || null,
        allowUserPackageChoice: allowChoice,
        issueReason: reason.trim(),
        supportTicketRef: ticket.trim() || undefined,
        validHours,
        maxSuccessfulPayments: maxPay,
      }),
    onSuccess: (row) => {
      setIssued(row)
      void qc.invalidateQueries({ queryKey: ['superAdmin', 'cpl-history'] })
      setMsg('발급 완료')
    },
    onError: (err) => setMsg(adminError(err)),
  })

  const revoke = useMutation({
    mutationFn: (id: string) => superAdminApi.revokeCustomerPaymentLink(id),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ['superAdmin', 'cpl-history'] }),
  })

  return (
    <div className="flex flex-col gap-6 text-sm">
      <h1 className="text-xl font-semibold">개인 결제 링크</h1>
      <p className="text-gray-600">
        고객지원용 전용 웹 결제 링크입니다. LIVE 결제·임의 할인 입력은 불가합니다. 운영 플래그는 환경변수와 DB 설정이 모두
        켜져야 활성화됩니다.
      </p>

      {feature.data && (
        <div className="rounded border border-gray-200 bg-gray-50 p-4">
          <p>
            ENV: {feature.data.envEnabled ? 'ON' : 'OFF'} · DB: {feature.data.dbEnabled ? 'ON' : 'OFF'} · 운영:{' '}
            {feature.data.operational ? '활성' : '비활성'}
          </p>
          <button
            type="button"
            className="mt-2 underline"
            onClick={() => toggleDb.mutate(!feature.data.dbEnabled)}
          >
            DB 플래그 {feature.data.dbEnabled ? '끄기' : '켜기'} (슈퍼관리자)
          </button>
        </div>
      )}

      <form
        className="flex flex-wrap items-end gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          lookup.mutate()
        }}
      >
        <label className="flex flex-col gap-1">
          회원 검색 (이메일·닉네임·UUID)
          <input className="rounded border px-2 py-1" value={q} onChange={(e) => setQ(e.target.value)} />
        </label>
        <button type="submit" className="underline">
          검색
        </button>
      </form>

      {member && (
        <div className="rounded border p-3">
          <p>
            {String(member.email)} · {String(member.nickname)} · 국가 {String(member.country ?? '—')} · 잔액{' '}
            {formatCreditsCount(Number(member.balance ?? 0))}
          </p>
        </div>
      )}

      <div className="grid gap-3 md:grid-cols-2">
        <label className="flex flex-col gap-1">
          발급 사유
          <textarea className="min-h-20 rounded border px-2 py-1" value={reason} onChange={(e) => setReason(e.target.value)} />
        </label>
        <div className="flex flex-col gap-2">
          <label className="flex flex-col gap-1">
            문의 티켓 ID
            <input className="rounded border px-2 py-1" value={ticket} onChange={(e) => setTicket(e.target.value)} />
          </label>
          <label className="flex items-center gap-2">
            <input type="checkbox" checked={allowChoice} onChange={(e) => setAllowChoice(e.target.checked)} />
            회원이 패키지 선택
          </label>
          {!allowChoice && (
            <select className="rounded border px-2 py-1" value={packageId} onChange={(e) => setPackageId(e.target.value)}>
              <option value="">패키지 선택</option>
              {(packages.data ?? [])
                .filter((p) => p.active)
                .map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name} · {formatCount(p.credits)} 크레딧
                  </option>
                ))}
            </select>
          )}
          <label className="flex flex-col gap-1">
            유효 시간(기본 72)
            <input
              type="number"
              className="w-24 rounded border px-2 py-1"
              value={validHours}
              onChange={(e) => setValidHours(Number(e.target.value))}
            />
          </label>
          <label className="flex flex-col gap-1">
            성공 가능 횟수(기본 1)
            <input
              type="number"
              className="w-24 rounded border px-2 py-1"
              min={1}
              max={10}
              value={maxPay}
              onChange={(e) => setMaxPay(Number(e.target.value))}
            />
          </label>
          <button
            type="button"
            className="w-fit rounded bg-indigo-600 px-3 py-2 text-white disabled:opacity-50"
            disabled={!member || !reason.trim() || issue.isPending}
            onClick={() => issue.mutate()}
          >
            링크 생성
          </button>
        </div>
      </div>

      {issued && (
        <div className="rounded border border-indigo-200 bg-indigo-50 p-4" role="status">
          <p className="font-semibold">생성됨 · 상태 {String(issued.linkStatus)}</p>
          <p className="mt-1 break-all font-mono text-xs">{String(issued.paymentUrl)}</p>
          <p className="mt-1 text-xs">보안 코드: {String(issued.securityCode)}</p>
          <div className="mt-2 flex flex-wrap gap-3">
            <button type="button" className="underline" onClick={() => void copy(String(issued.paymentUrl))}>
              링크 복사
            </button>
            <button
              type="button"
              className="underline"
              onClick={() => {
                const email = issued.email as { subject?: string; body?: string } | undefined
                if (email?.body) void copy(`${email.subject ?? ''}\n\n${email.body}`)
              }}
            >
              이메일 복사
            </button>
          </div>
        </div>
      )}

      {msg && <p className="text-gray-700">{msg}</p>}

      <section>
        <h2 className="text-lg font-semibold">발급 이력</h2>
        <ul className="mt-2 divide-y rounded border">
          {(history.data?.content ?? []).map((row) => (
            <li key={String(row.id)} className="flex flex-wrap items-center justify-between gap-2 px-3 py-2">
              <span>
                {String(row.targetEmail)} · {String(row.linkStatus)} · 만료 {String(row.expiresAt)}
              </span>
              <div className="flex gap-2">
                {row.linkStatus !== 'REVOKED' && row.linkStatus !== 'USED' && (
                  <button type="button" className="text-red-700 underline" onClick={() => revoke.mutate(String(row.id))}>
                    폐기
                  </button>
                )}
              </div>
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}