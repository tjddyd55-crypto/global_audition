'use client'

import { useState } from 'react'
import { toast } from 'sonner'
import { shortlistCopy as sc } from './shortlistCopy'

/** 지원자 행의 내부 메모. 관심(★) 지원자에게만 남길 수 있다(서버 정책과 같음). 지원자에게는 보이지 않는다. */
export function ApplicantRowMemo({ name, starred, memo, disabled, onSave }: {
  name: string
  starred: boolean
  memo: string | null | undefined
  disabled?: boolean
  onSave: (memo: string) => Promise<void>
}) {
  const [open, setOpen] = useState(false)
  const [draft, setDraft] = useState(memo ?? '')
  const [saving, setSaving] = useState(false)
  if (!starred) {
    return <span className="text-[11px] text-gray-400" title={sc.memoNeedsStar}>{sc.memo}</span>
  }
  if (!open) {
    return <button type="button" className="w-14 truncate text-center text-xs text-violet-700 underline-offset-2 hover:underline sm:w-auto sm:max-w-[9rem] sm:text-left" title={memo || sc.memoAdd}
      onClick={() => { setDraft(memo ?? ''); setOpen(true) }}>{memo ? `📝 ${memo}` : `+ ${sc.memo}`}</button>
  }
  // 행 위에 겹쳐 띄운다: 좁은 화면에서도 카드를 밀어내지 않는다(행 컨테이너가 relative).
  return <div data-testid="row-memo-editor" className="absolute inset-x-0 top-10 z-20 flex flex-col gap-1 rounded-xl border border-amber-200 bg-white p-2 shadow-lg">
    <textarea autoComplete="off" name="internal-memo" aria-label={sc.memoLabel(name)} maxLength={1000} rows={2} value={draft} onChange={e => setDraft(e.target.value)} autoFocus className="w-full rounded border border-gray-300 p-2 text-sm" />
    <div className="flex justify-end gap-3 text-sm">
      <button type="button" onClick={() => setOpen(false)}>{sc.memoCancel}</button>
      <button type="button" disabled={saving || disabled} className="font-semibold text-violet-700 disabled:opacity-50" onClick={async () => {
        setSaving(true)
        try { await onSave(draft); toast.success(sc.memoSaved); setOpen(false) } catch { toast.error(sc.memoFailed) } finally { setSaving(false) }
      }}>{sc.memoSave}</button>
    </div>
  </div>
}
