'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { AdminCard } from '@/components/admin/AdminCard'
import { DataTable, type DataTableColumn } from '@/components/admin/DataTable'
import { superAdminApi, type CreditPackageRow } from '@/shared/api/superAdmin'
import { CreditCatalogPolicyPanel } from './CreditCatalogPolicyPanel'
import { LAYOUT } from '@/shared/design-tokens'
import { formatNumericInput, parseNonNegativeInt } from '@/shared/utils/numberFormat'
import { formatWholeUsd, isWholeUsdDollars, parseWholeUsdDollars } from '@/shared/money/currency'
import { formatCreditsCount } from '@/shared/money/creditsDisplay'

type FormState = {
  name: string
  price: string
  credits: string
  bonusCredits: string
  active: boolean
  sortOrder: string
  description: string
  productCode: string
  featured: boolean
  tossEnabled: boolean
  paypalEnabled: boolean
  personalLinkEnabled: boolean
  countryCodes: string
  saleStartsAt: string
  saleEndsAt: string
}

const emptyForm: FormState = {
  name: '',
  price: '',
  credits: '0',
  bonusCredits: '0',
  active: true,
  sortOrder: '0',
  description: '',
  productCode: '',
  featured: false,
  tossEnabled: true,
  paypalEnabled: true,
  personalLinkEnabled: true,
  countryCodes: '',
  saleStartsAt: '',
  saleEndsAt: '',
}

function rowToForm(p: CreditPackageRow): FormState {
  return {
    name: p.name,
    price: formatNumericInput(String(p.price)),
    credits: formatNumericInput(String(p.credits)),
    bonusCredits: '0',
    active: p.active,
    sortOrder: formatNumericInput(String(p.sortOrder ?? 0)),
    description: p.description ?? '',
    productCode: p.productCode ?? '',
    featured: Boolean(p.featured),
    tossEnabled: p.tossEnabled !== false,
    paypalEnabled: p.paypalEnabled !== false,
    personalLinkEnabled: p.personalLinkEnabled !== false,
    countryCodes: (p.countryCodes ?? []).join(','),
    saleStartsAt: p.saleStartsAt ?? '',
    saleEndsAt: p.saleEndsAt ?? '',
  }
}

function CommerceFields({ form, setForm }: { form: FormState; setForm: (next: FormState) => void }) {
  const fieldStyle = { height: 36, padding: '0 10px', borderRadius: 8, border: '1px solid #ddd', fontSize: 14 } as const
  return (
    <>
      <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
        설명
        <input style={fieldStyle} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
      </label>
      <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
        상품 ID (예: credits_200, 비우면 내부 전용)
        <input style={fieldStyle} value={form.productCode} onChange={(e) => setForm({ ...form, productCode: e.target.value })} />
      </label>
      <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
        <input type="checkbox" checked={form.featured} onChange={(e) => setForm({ ...form, featured: e.target.checked })} />
        추천 상품
      </label>
      <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
        <input type="checkbox" checked={form.tossEnabled} onChange={(e) => setForm({ ...form, tossEnabled: e.target.checked })} />
        웹 토스
      </label>
      <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
        <input type="checkbox" checked={form.paypalEnabled} onChange={(e) => setForm({ ...form, paypalEnabled: e.target.checked })} />
        웹 PayPal
      </label>
      <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
        <input type="checkbox" checked={form.personalLinkEnabled} onChange={(e) => setForm({ ...form, personalLinkEnabled: e.target.checked })} />
        개인 결제 링크
      </label>
      <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
        판매 국가 (비우면 제한 없음, 예: KR,US)
        <input style={fieldStyle} value={form.countryCodes} onChange={(e) => setForm({ ...form, countryCodes: e.target.value })} />
      </label>
      <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
        판매 시작 (ISO, 비우면 제한 없음)
        <input style={fieldStyle} value={form.saleStartsAt} onChange={(e) => setForm({ ...form, saleStartsAt: e.target.value })} />
      </label>
      <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
        판매 종료 (ISO)
        <input style={fieldStyle} value={form.saleEndsAt} onChange={(e) => setForm({ ...form, saleEndsAt: e.target.value })} />
      </label>
      <p style={{ fontSize: 12, color: '#6b7280' }}>보너스 크레딧은 기본 상품에 붙이지 않습니다. 웹 가격은 크레딧 수량과 같게 저장됩니다.</p>
    </>
  )
}

function formToPayload(f: FormState) {
  const credits = parseNonNegativeInt(f.credits, 0)
  const countries = f.countryCodes.split(',').map((code) => code.trim().toUpperCase()).filter((code) => code.length === 2)
  return {
    name: f.name,
    price: credits,
    credits,
    bonusCredits: 0,
    active: f.active,
    sortOrder: parseNonNegativeInt(f.sortOrder, 0),
    description: f.description.trim() || null,
    productCode: f.productCode.trim() || null,
    featured: f.featured,
    tossEnabled: f.tossEnabled,
    paypalEnabled: f.paypalEnabled,
    personalLinkEnabled: f.personalLinkEnabled,
    countryCodes: countries,
    clearSaleWindow: !f.saleStartsAt && !f.saleEndsAt,
    saleStartsAt: f.saleStartsAt ? new Date(f.saleStartsAt).toISOString() : null,
    saleEndsAt: f.saleEndsAt ? new Date(f.saleEndsAt).toISOString() : null,
  }
}

export default function SuperAdminCreditPackagesPage() {
  const qc = useQueryClient()
  const { data: packages, isLoading, error, refetch, isFetching } = useQuery({
    queryKey: ['superAdmin', 'credit-packages'],
    queryFn: () => superAdminApi.listCreditPackages(),
  })

  const [createForm, setCreateForm] = useState<FormState>(emptyForm)
  const [editingId, setEditingId] = useState<string | null>(null)
  const [editForm, setEditForm] = useState<FormState>(emptyForm)

  const createMut = useMutation({
    mutationFn: () => superAdminApi.createCreditPackage(formToPayload(createForm)),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['superAdmin', 'credit-packages'] })
      setCreateForm(emptyForm)
    },
  })

  const updateMut = useMutation({
    mutationFn: ({ id, body }: { id: string; body: FormState }) =>
      superAdminApi.updateCreditPackage(id, formToPayload(body)),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['superAdmin', 'credit-packages'] })
      setEditingId(null)
    },
  })

  const deleteMut = useMutation({
    mutationFn: (id: string) => superAdminApi.deleteCreditPackage(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['superAdmin', 'credit-packages'] }),
  })

  const startEdit = (p: CreditPackageRow) => {
    setEditingId(p.id)
    setEditForm(rowToForm(p))
  }

  const fieldStyle = { height: 36, padding: '0 10px', borderRadius: 8, border: '1px solid #ddd', fontSize: 14 } as const

  const columns: DataTableColumn<CreditPackageRow>[] = [
    {
      id: 'sort',
      header: '표시 순서',
      cell: (r) => formatCreditsCount(r.sortOrder ?? 0),
    },
    { id: 'code', header: '상품 ID', cell: (r) => r.productCode ?? '—' },
    { id: 'name', header: '패키지명', cell: (r) => r.name },
    { id: 'featured', header: '추천', cell: (r) => (r.featured ? '예' : '아니오') },
    {
      id: 'price',
      header: '판매 가격(USD)',
      cell: (r) => formatWholeUsd(Number(r.price)),
    },
    {
      id: 'credits',
      header: '기본 크레딧',
      cell: (r) => `${formatCreditsCount(Number(r.credits))} 크레딧`,
    },
    {
      id: 'bonus',
      header: '보너스 크레딧',
      cell: (r) => `${formatCreditsCount(Number(r.bonusCredits))} 크레딧`,
    },
    {
      id: 'active',
      header: '판매 활성화',
      cell: (r) => (r.active ? '예' : '아니오'),
    },
    {
      id: 'actions',
      header: '',
      cell: (r) => (
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <button
            type="button"
            onClick={() => startEdit(r)}
            style={{ padding: '6px 12px', borderRadius: 8, border: '1px solid #c4b5fd', background: '#faf5ff', fontSize: 13 }}
          >
            수정
          </button>
          <button
            type="button"
            onClick={() => {
              if (confirm('이 패키지를 삭제할까요?')) deleteMut.mutate(r.id)
            }}
            style={{ padding: '6px 12px', borderRadius: 8, border: '1px solid #fecaca', background: '#fef2f2', fontSize: 13 }}
          >
            삭제
          </button>
        </div>
      ),
    },
  ]

  return (
    <div style={{ padding: `0 ${LAYOUT.containerPaddingPx}px` }}>
      <CreditCatalogPolicyPanel />
      <AdminCard title="크레딧 패키지">
        <p className="mb-3 text-sm text-gray-600">
          웹 가격은 크레딧 수량과 같은 정수 USD 입니다. 보너스는 없습니다. 여기서 가격을 고쳐도 이미 만든 주문·원장과 스토어 가격은 바뀌지 않습니다.
          스토어 판매는 등록 상태가 REGISTERED 이고 채널이 켜진 뒤에만 가능합니다.
        </p>
        {isLoading && <p>불러오는 중…</p>}
        {error && (
          <div role="alert" className="flex flex-wrap items-center gap-3 text-red-700">
            목록을 불러오지 못했습니다.
            <button type="button" disabled={isFetching} onClick={() => void refetch()} className="rounded border px-3 py-1">
              다시 시도
            </button>
          </div>
        )}
        {deleteMut.isError && <p role="alert" className="text-red-700">패키지를 삭제하지 못했습니다.</p>}
        {packages && <DataTable columns={columns} rows={packages} emptyMessage="등록된 크레딧 패키지가 없습니다." getRowKey={(r) => r.id} />}
      </AdminCard>

      <AdminCard title="패키지 추가">
        <div style={{ display: 'grid', gap: 12, maxWidth: 480 }}>
          <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
            패키지명
            <input
              style={fieldStyle}
              value={createForm.name}
              onChange={(e) => setCreateForm((f) => ({ ...f, name: e.target.value }))}
            />
          </label>
          <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
            판매 가격(USD)
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <input
                type="text"
                inputMode="numeric"
                autoComplete="off"
                style={{ ...fieldStyle, flex: 1 }}
                value={createForm.price}
                onChange={(e) => setCreateForm((f) => ({ ...f, price: formatNumericInput(e.target.value) }))}
              />
              <span style={{ fontSize: 14, color: '#555' }}>$</span>
            </div>
          </label>
          <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
            기본 크레딧
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <input
                type="text"
                inputMode="numeric"
                autoComplete="off"
                style={{ ...fieldStyle, flex: 1 }}
                value={createForm.credits}
                onChange={(e) => setCreateForm((f) => ({ ...f, credits: formatNumericInput(e.target.value) }))}
              />
              <span style={{ fontSize: 14, color: '#555' }}>크레딧</span>
            </div>
          </label>
          <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
            보너스 크레딧
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <input
                type="text"
                inputMode="numeric"
                autoComplete="off"
                style={{ ...fieldStyle, flex: 1 }}
                value="0"
                disabled
                readOnly
              />
              <span style={{ fontSize: 14, color: '#555' }}>크레딧</span>
            </div>
          </label>
          <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
            표시 순서
            <input
              type="text"
              inputMode="numeric"
              autoComplete="off"
              style={fieldStyle}
              value={createForm.sortOrder}
              onChange={(e) => setCreateForm((f) => ({ ...f, sortOrder: formatNumericInput(e.target.value) }))}
            />
          </label>
          <CommerceFields form={createForm} setForm={setCreateForm} />
          <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
            <input
              type="checkbox"
              checked={createForm.active}
              onChange={(e) => setCreateForm((f) => ({ ...f, active: e.target.checked }))}
            />
            판매 활성화
          </label>
          <button
            type="button"
            disabled={!createForm.name.trim() || !isWholeUsdDollars(parseWholeUsdDollars(createForm.price, 0)) || createMut.isPending}
            onClick={() => createMut.mutate()}
            style={{
              padding: '10px 18px',
              borderRadius: 8,
              border: 'none',
              background: '#7c3aed',
              color: '#fff',
              fontWeight: 600,
              alignSelf: 'flex-start',
            }}
          >
            추가
          </button>
        </div>
        {createMut.isError && <p style={{ color: '#b91c1c', marginTop: 12 }}>추가 실패</p>}
      </AdminCard>

      {editingId && (
        <AdminCard title="패키지 수정">
          <div style={{ display: 'grid', gap: 12, maxWidth: 480 }}>
            <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
              패키지명
              <input
                type="text"
                style={fieldStyle}
                value={editForm.name}
                onChange={(e) => setEditForm((f) => ({ ...f, name: e.target.value }))}
              />
            </label>
            <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
              판매 가격(USD)
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <input
                  type="text"
                  inputMode="numeric"
                  autoComplete="off"
                  style={{ ...fieldStyle, flex: 1 }}
                  value={editForm.price}
                  onChange={(e) => setEditForm((f) => ({ ...f, price: formatNumericInput(e.target.value) }))}
                />
                <span style={{ fontSize: 14, color: '#555' }}>$</span>
              </div>
            </label>
            <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
              기본 크레딧
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <input
                  type="text"
                  inputMode="numeric"
                  autoComplete="off"
                  style={{ ...fieldStyle, flex: 1 }}
                  value={editForm.credits}
                  onChange={(e) => setEditForm((f) => ({ ...f, credits: formatNumericInput(e.target.value) }))}
                />
                <span style={{ fontSize: 14, color: '#555' }}>크레딧</span>
              </div>
            </label>
            <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
              보너스 크레딧
              <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <input
                  type="text"
                  inputMode="numeric"
                  autoComplete="off"
                  style={{ ...fieldStyle, flex: 1 }}
                  value="0"
                  disabled
                  readOnly
                />
                <span style={{ fontSize: 14, color: '#555' }}>크레딧</span>
              </div>
            </label>
            <label style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: 14 }}>
              표시 순서
              <input
                type="text"
                inputMode="numeric"
                autoComplete="off"
                style={fieldStyle}
                value={editForm.sortOrder}
                onChange={(e) => setEditForm((f) => ({ ...f, sortOrder: formatNumericInput(e.target.value) }))}
              />
            </label>
            <CommerceFields form={editForm} setForm={setEditForm} />
            <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 14 }}>
              <input
                type="checkbox"
                checked={editForm.active}
                onChange={(e) => setEditForm((f) => ({ ...f, active: e.target.checked }))}
              />
              판매 활성화
            </label>
            <PackageInsight packageId={editingId} />
            <div style={{ display: 'flex', gap: 8 }}>
              <button
                type="button"
                onClick={() => updateMut.mutate({ id: editingId, body: editForm })}
                disabled={updateMut.isPending}
                style={{
                  padding: '10px 18px',
                  borderRadius: 8,
                  border: 'none',
                  background: '#7c3aed',
                  color: '#fff',
                  fontWeight: 600,
                }}
              >
                저장
              </button>
              <button type="button" onClick={() => setEditingId(null)} style={{ padding: '10px 18px', borderRadius: 8 }}>
                취소
              </button>
            </div>
          </div>
          {updateMut.isError && <p style={{ color: '#b91c1c', marginTop: 12 }}>저장 실패</p>}
        </AdminCard>
      )}
    </div>
  )
}

function PackageInsight({ packageId }: { packageId: string }) {
  const history = useQuery({
    queryKey: ['superAdmin', 'credit-package-history', packageId],
    queryFn: () => superAdminApi.creditPackageHistory(packageId),
  })
  const economics = useQuery({
    queryKey: ['superAdmin', 'credit-package-economics', packageId],
    queryFn: () => superAdminApi.creditPackageEconomics(packageId),
  })
  const plan = economics.data?.storePlan as Record<string, unknown> | undefined
  return (
    <div className="mt-4 space-y-3 text-sm">
      <div>
        <p className="font-medium">변경 이력</p>
        {(history.data ?? []).length === 0 ? <p className="text-gray-500">이력이 없습니다.</p> : null}
        <ul className="space-y-1">
          {(history.data ?? []).slice(0, 8).map((row) => (
            <li key={row.id}>{row.at} · {row.action} · 관리자 {row.adminId}</li>
          ))}
        </ul>
      </div>
      <div>
        <p className="font-medium">채널 실적 (예상과 확정을 구분)</p>
        <p className="text-xs text-gray-500">목표 수수료율은 정산에 쓰지 않습니다. 기록된 스토어 가격은 동기화 값이 아닙니다.</p>
        <pre className="overflow-auto rounded bg-gray-50 p-2 text-xs">{JSON.stringify({
          channels: economics.data?.channels,
          storeFacts: economics.data?.storeFacts,
          usedCreditAttribution: economics.data?.usedCreditAttribution,
          storePlan: plan,
        }, null, 2)}</pre>
      </div>
    </div>
  )
}
