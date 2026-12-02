import type { UiLocale } from '../i18n/uiLocales'
import type { LegalDocument, LegalOperator, LegalSection } from './types'
import { LEGAL_NON_KO_EN_NOTICE } from './types'

const sharedItemsKo: LegalSection[] = [
  {
    title: '1. 수집 항목 및 목적',
    paragraphs: [
      '회원가입(필수): 이메일, 비밀번호(암호화 저장), 닉네임, 생년월일, 국가 — 계정 생성·로그인·연령별 보호.',
      '프로필(선택): 이름, 성별, 사진, 소개·경력, 신체 정보, 외부 영상 링크(YouTube·Bilibili·TikTok·Instagram 등) — 오디션 지원·채널·인재 검색.',
      '미성년자: 법정대리인 동의 기록(토큰은 해시만 저장), 관계·연락 정보 — 국가별 미성년자 정책 준수.',
      '오디션: 지원서, 영상·이미지, 심사·투표 기록 — 지원·심사 운영.',
      '기획사: 회사명, 담당자·사업자 정보 — 기획사 승인·운영.',
      '결제: 주문번호, 결제 수단·금액·상태, PG·앱 스토어 거래 식별자(카드번호 등 민감 결제정보는 PG·스토어가 처리) — 크레딧 판매·환불·정산.',
      '자동 수집: 접속 로그, IP, 기기·푸시 토큰, 쿠키 — 보안·알림·통계.',
    ],
  },
  {
    title: '2. 보관 및 파기',
    paragraphs: [
      '회원 정보는 탈퇴 시 지체 없이 복구 불가능한 방식으로 파기하되, 전자상거래법·세무·정산을 위해 필요한 거래·원장 기록은 개인 식별 정보를 제거한 뒤 보관합니다.',
      '탈퇴 후 잔여 크레딧은 소멸하며 현금 환급되지 않습니다(탈퇴 전 동의).',
    ],
  },
  {
    title: '3. 처리 위탁 및 국외 이전',
    paragraphs: [
      'Railway Corporation: DB·애플리케이션 호스팅(미국).',
      'Cloudflare R2: 이미지·문서 저장(미국 등).',
      'Google Cloud Translation: 콘텐츠 자동 번역(미국 등).',
      'Google Firebase / Expo: Android 푸시 알림(미국 등).',
      '토스페이먼츠, PayPal, Apple App Store, Google Play: 결제 처리(각 사업자 소재국).',
    ],
  },
  {
    title: '4. 이용자 권리',
    paragraphs: [
      '열람·정정·삭제·동의 철회는 서비스 설정 또는 고객지원 이메일로 요청할 수 있습니다.',
      '공개 범위(채널·영상)는 회원이 직접 변경할 수 있습니다.',
    ],
  },
]

const sharedItemsEn: LegalSection[] = [
  {
    title: '1. Data we collect',
    paragraphs: [
      'Account (required): email, password (hashed), nickname, birth date, country.',
      'Profile (optional): name, gender, photos, bio, career, body metrics, external video links.',
      'Minors: guardian consent records (tokens stored hashed), relationship and contact details.',
      'Auditions: applications, videos/images, judging and voting records.',
      'Agencies: company and business contact data.',
      'Payments: order metadata and status; card numbers are handled by PG/app stores only.',
      'Automatic: logs, IP, device/push tokens, cookies.',
    ],
  },
  {
    title: '2. Retention and erasure',
    paragraphs: [
      'We erase personal data on account deletion where possible; ledger, tax, and settlement records are kept with identifiers removed.',
      'Remaining credits are forfeited on deletion (consent required).',
    ],
  },
  {
    title: '3. Processors and cross-border transfer',
    paragraphs: [
      'Railway (hosting), Cloudflare R2 (media), Google Cloud Translation, Firebase/Expo (push), Toss Payments, PayPal, Apple IAP, Google Play.',
    ],
  },
  {
    title: '4. Your rights',
    paragraphs: ['You may request access, correction, deletion, or consent withdrawal via settings or support email.'],
  },
]

function operatorBlock(op: LegalOperator, locale: UiLocale): string[] {
  const name = locale === 'ko' ? op.operatorNameKo : op.operatorNameEn
  const address = locale === 'ko' ? op.addressKo : op.addressEn
  const lines = [
    locale === 'ko' ? `운영자: ${name}` : `Operator: ${name}`,
    locale === 'ko' ? `대표: ${op.representativeName}` : `Representative: ${op.representativeName}`,
    locale === 'ko'
      ? `사업자등록번호: ${op.businessRegistrationNumber}`
      : `Business registration: ${op.businessRegistrationNumber}`,
  ]
  if (address) lines.push(locale === 'ko' ? `주소: ${address}` : `Address: ${address}`)
  if (op.contactEmail) lines.push(locale === 'ko' ? `이메일: ${op.contactEmail}` : `Email: ${op.contactEmail}`)
  if (op.contactPhone) lines.push(locale === 'ko' ? `연락처: ${op.contactPhone}` : `Phone: ${op.contactPhone}`)
  return lines
}

function buildPrivacy(locale: UiLocale, op: LegalOperator): LegalDocument {
  const isKo = locale === 'ko'
  const isEn = locale === 'en'
  const title = isKo ? '개인정보 처리방침' : isEn ? 'Privacy Policy' : isKo ? '' : locale === 'ja' ? 'プライバシーポリシー' : 'Privacy Policy'
  const resolvedTitle =
    locale === 'mn'
      ? 'Нууцлалын бодлого'
      : locale === 'km'
        ? 'គោលការណ៍​ឯកជនភាព'
        : locale === 'uz'
          ? 'Maxfiylik siyosati'
          : locale === 'zh-CN'
            ? '隐私政策'
            : locale === 'zh-TW'
              ? '隱私權政策'
              : title
  const sections: LegalSection[] = [
    {
      title: isKo ? '운영자 정보' : 'Operator',
      paragraphs: operatorBlock(op, isKo ? 'ko' : 'en'),
    },
    ...(isKo ? sharedItemsKo : isEn ? sharedItemsEn : sharedItemsEn),
  ]
  const legalNotice = isKo
    ? '본 방침의 법적 해석에 관하여 한국어 본문이 우선합니다.'
    : isEn
      ? 'The Korean version prevails if translations differ.'
      : LEGAL_NON_KO_EN_NOTICE[locale as keyof typeof LEGAL_NON_KO_EN_NOTICE] ?? LEGAL_NON_KO_EN_NOTICE.ja
  return {
    title: resolvedTitle,
    effectiveDate: op.privacyEffectiveDate,
    legalNotice,
    sections,
  }
}

export function getPrivacyDocument(locale: UiLocale, operator: LegalOperator): LegalDocument {
  return buildPrivacy(locale, operator)
}