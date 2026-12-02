import type { UiLocale } from '../i18n/uiLocales'
import type { LegalDocument, LegalOperator, LegalSection } from './types'
import { LEGAL_NON_KO_EN_NOTICE } from './types'

const termsKo: LegalSection[] = [
  {
    title: '제1조 목적',
    paragraphs: [
      '본 약관은 GLOBAL AUDITION 웹·앱 서비스의 이용 조건, 회원과 회사의 권리·의무를 정합니다.',
    ],
  },
  {
    title: '제8조 회원의 의무 및 불량 콘텐츠',
    paragraphs: [
      '회원은 음란·폭력·혐오·괴롭힘·사기·스팸 등 불법 또는 타인의 권리를 침해하는 콘텐츠를 게시할 수 없습니다.',
      '위반 시 콘텐츠 숨김·삭제, 이용 제한, 신고 처리 절차가 적용됩니다.',
    ],
  },
  {
    title: '제13조 탈퇴',
    paragraphs: [
      '회원은 설정 또는 고객지원을 통해 탈퇴할 수 있습니다. 잔여 크레딧 소멸·진행 중 거래 제한은 별도 고지를 따릅니다.',
    ],
  },
]

const termsEn: LegalSection[] = [
  {
    title: 'Article 1 — Purpose',
    paragraphs: ['These Terms govern use of the GLOBAL AUDITION web and mobile services.'],
  },
  {
    title: 'Article 8 — Member conduct and harmful content',
    paragraphs: [
      'You must not post unlawful, abusive, fraudulent, spam, or rights-infringing content.',
      'We may hide, delete, or restrict accounts after reports or moderation.',
    ],
  },
  {
    title: 'Article 13 — Account deletion',
    paragraphs: ['You may delete your account in settings or via support; credit forfeiture rules apply.'],
  },
]

export function getTermsDocument(locale: UiLocale, operator: LegalOperator): LegalDocument {
  const isKo = locale === 'ko'
  const isEn = locale === 'en'
  const title = isKo
    ? '서비스 이용약관'
    : isEn
      ? 'Terms of Service'
      : locale === 'ja'
        ? '利用規約'
        : locale === 'zh-CN'
          ? '服务条款'
          : locale === 'zh-TW'
            ? '服務條款'
            : locale === 'mn'
              ? 'Үйлчилгээний нөхцөл'
              : locale === 'km'
                ? 'លក្ខខណ្ឌ​ប្រើប្រាស់'
                : locale === 'uz'
                  ? 'Foydalanish shartlari'
                  : 'Terms of Service'
  const legalNotice = isKo
    ? '약관 해석에 있어 한국어 본문이 우선합니다.'
    : isEn
      ? 'The Korean version prevails if translations differ.'
      : LEGAL_NON_KO_EN_NOTICE[locale as keyof typeof LEGAL_NON_KO_EN_NOTICE]
  return {
    title,
    effectiveDate: operator.termsEffectiveDate,
    legalNotice,
    sections: isKo ? termsKo : termsEn,
  }
}