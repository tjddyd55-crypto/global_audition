'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { adminContentReportsApi, type AdminContentReport } from '@/shared/api/adminContentReports'

const STATUS_LABEL: Record<string, string> = {
  OPEN: '미처리',
  HIDDEN: '숨김',
  DELETED: '삭제',
  DISMISSED: '기각',
}

export default function AdminContentReportsPage() {
  const qc = useQueryClient()
  const [filter, setFilter] = useState<string>('OPEN')
  const query = useQuery({
    queryKey: ['admin', 'content-reports', filter],
    queryFn: () => adminContentReportsApi.list(filter || undefined),
  })
  const resolve = useMutation({
    mutationFn: (payload: { id: string; status: string; note?: string }) => adminContentReportsApi.resolve(payload.id, payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['admin', 'content-reports'] }),
  })

  return (
    <div className="flex flex-col gap-4 p-4" data-testid="admin-content-reports">
      <h1 className="text-xl font-bold">UGC 신고 처리</h1>
      <div className="flex gap-2 text-sm">
        {['OPEN', 'HIDDEN', 'DELETED', 'DISMISSED', ''].map((s) => (
          <button
            key={s || 'ALL'}
            type="button"
            className={`rounded px-3 py-1 ${filter === s ? 'bg-neutral-900 text-white' : 'bg-neutral-100'}`}
            onClick={() => setFilter(s)}
          >
            {s ? STATUS_LABEL[s] ?? s : '전체'}
          </button>
        ))}
      </div>
      <ul className="flex flex-col gap-3">
        {(query.data ?? []).map((r) => (
          <ReportRow key={r.id} row={r} onResolve={(status) => resolve.mutate({ id: r.id, status, note: '' })} />
        ))}
      </ul>
    </div>
  )
}

function ReportRow({ row, onResolve }: { row: AdminContentReport; onResolve: (status: string) => void }) {
  return (
    <li className="rounded-lg border border-neutral-200 p-3 text-sm">
      <p>
        <strong>{row.targetType}</strong> · {row.reason} · {STATUS_LABEL[row.status] ?? row.status}
      </p>
      <p className="text-neutral-600">대상 {row.targetId}</p>
      {row.detail ? <p className="text-neutral-700">{row.detail}</p> : null}
      {row.status === 'OPEN' ? (
        <div className="mt-2 flex flex-wrap gap-2">
          <button type="button" className="rounded bg-amber-600 px-2 py-1 text-white" onClick={() => onResolve('HIDDEN')}>
            숨김
          </button>
          <button type="button" className="rounded bg-red-700 px-2 py-1 text-white" onClick={() => onResolve('DELETED')}>
            삭제
          </button>
          <button type="button" className="rounded bg-neutral-500 px-2 py-1 text-white" onClick={() => onResolve('DISMISSED')}>
            기각
          </button>
        </div>
      ) : null}
    </li>
  )
}