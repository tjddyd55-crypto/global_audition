import type { LegalOperator } from './types'

export const DEFAULT_OPERATOR: LegalOperator = {
  operatorNameKo: '올인원솔루션',
  operatorNameEn: 'allinonesolution',
  representativeName: '박성용',
  businessRegistrationNumber: '232-51-00991',
  addressKo: null,
  addressEn: null,
  contactEmail: 'tjddyd55@gmail.com',
  contactPhone: null,
  privacyEffectiveDate: '2026-12-02',
  termsEffectiveDate: '2026-12-02',
}

function str(v: unknown): string {
  return typeof v === 'string' ? v : ''
}

function opt(v: unknown): string | null {
  const s = str(v).trim()
  return s ? s : null
}

export function parseLegalOperator(raw: unknown): LegalOperator {
  const o = raw && typeof raw === 'object' ? (raw as Record<string, unknown>) : {}
  return {
    operatorNameKo: str(o.operatorNameKo) || DEFAULT_OPERATOR.operatorNameKo,
    operatorNameEn: str(o.operatorNameEn) || DEFAULT_OPERATOR.operatorNameEn,
    representativeName: str(o.representativeName) || DEFAULT_OPERATOR.representativeName,
    businessRegistrationNumber: str(o.businessRegistrationNumber) || DEFAULT_OPERATOR.businessRegistrationNumber,
    addressKo: opt(o.addressKo),
    addressEn: opt(o.addressEn),
    contactEmail: opt(o.contactEmail),
    contactPhone: opt(o.contactPhone),
    privacyEffectiveDate: str(o.privacyEffectiveDate) || DEFAULT_OPERATOR.privacyEffectiveDate,
    termsEffectiveDate: str(o.termsEffectiveDate) || DEFAULT_OPERATOR.termsEffectiveDate,
  }
}

export async function fetchLegalOperator(): Promise<LegalOperator> {
  const origin = (process.env.BACKEND_PROXY_ORIGIN || 'http://127.0.0.1:8081').trim().replace(/\/+$/, '')
  try {
    const res = await fetch(`${origin}/api/public/config`, { cache: 'no-store' })
    if (!res.ok) return DEFAULT_OPERATOR
    const json = (await res.json()) as { legal?: unknown }
    return parseLegalOperator(json.legal)
  } catch {
    return DEFAULT_OPERATOR
  }
}