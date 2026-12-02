import type { UiLocale } from '../i18n/uiLocales'

export type LegalOperator = {
  operatorNameKo: string
  operatorNameEn: string
  representativeName: string
  businessRegistrationNumber: string
  addressKo: string | null
  addressEn: string | null
  contactEmail: string | null
  contactPhone: string | null
  privacyEffectiveDate: string
  termsEffectiveDate: string
}

export type LegalSection = {
  title: string
  paragraphs: string[]
}

export type LegalDocument = {
  title: string
  effectiveDate: string
  legalNotice: string
  sections: LegalSection[]
}

export type LegalDocKind = 'privacy' | 'terms'

export const LEGAL_NON_KO_EN_NOTICE: Record<Exclude<UiLocale, 'ko' | 'en'>, string> = {
  mn: 'Хууль зүйн хүчинтэй хувилбар нь солонгос хэл дээрх текст юм.',
  km: 'ឯកសារមានសុពលភាពច្បាប់គឺកំណត់ជាភាសាកូរ៉េ។',
  uz: 'Huquqiy kuchga ega matn — koreyscha versiya.',
  'zh-CN': '具有法律效力的版本为韩文正本。',
  'zh-TW': '具有法律效力的版本為韓文正本。',
  ja: '法的効力を有するのは韓国語版です。',
}