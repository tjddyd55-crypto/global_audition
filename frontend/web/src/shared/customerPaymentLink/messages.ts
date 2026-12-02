import { UI_LOCALES } from '@/shared/i18n/uiLocales'

export type CustomerPayLocale = (typeof UI_LOCALES)[number]

export const CUSTOMER_PAY_LOCALES: CustomerPayLocale[] = [...UI_LOCALES]

export type CustomerPayMessages = {
  title: string
  loginCta: string
  wrongAccount: string
  linkExpired: string
  linkRevoked: string
  linkUsed: string
  featureOff: string
  memberLabel: string
  balanceLabel: string
  packagesLabel: string
  methodsLabel: string
  noMethods: string
  payCta: string
  policyTitle: string
  policyBody: string
  refundTitle: string
  refundBody: string
  supportTitle: string
  supportBody: string
  successTitle: string
  successBody: string
  failTitle: string
  receiptOrder: string
  language: string
}

const EN: CustomerPayMessages = {
  title: 'Secure credit payment',
  loginCta: 'Sign in to continue',
  wrongAccount: 'This link is assigned to another member. Sign in with the correct account.',
  linkExpired: 'This payment link has expired.',
  linkRevoked: 'This payment link is no longer valid.',
  linkUsed: 'This payment link has already been used.',
  featureOff: 'Customer payment links are not available right now.',
  memberLabel: 'Account',
  balanceLabel: 'Current balance',
  packagesLabel: 'Credit package',
  methodsLabel: 'Payment method',
  noMethods: 'No active payment methods are available for your country. Contact support.',
  payCta: 'Pay now',
  policyTitle: 'Payment policy',
  policyBody: 'Charges use list prices only. Credits are added after the payment provider confirms success.',
  refundTitle: 'Refund policy',
  refundBody: 'Refunds follow platform rules for credit purchases. Support can advise on your order.',
  supportTitle: 'Support',
  supportBody: 'If payment fails, reply to your support ticket with the order number shown here.',
  successTitle: 'Payment complete',
  successBody: 'Credits will appear in your balance once verification finishes.',
  failTitle: 'Payment failed',
  receiptOrder: 'Order number',
  language: 'Language',
}

const KO: CustomerPayMessages = {
  ...EN,
  title: '안전한 크레딧 결제',
  loginCta: '로그인 후 계속',
  wrongAccount: '이 링크는 다른 회원에게 발급되었습니다. 올바른 계정으로 로그인해 주세요.',
  linkExpired: '결제 링크가 만료되었습니다.',
  linkRevoked: '결제 링크가 폐기되었습니다.',
  linkUsed: '이미 사용된 결제 링크입니다.',
  featureOff: '개인 결제 링크 기능이 현재 비활성화되어 있습니다.',
  memberLabel: '계정',
  balanceLabel: '현재 잔액',
  packagesLabel: '충전 패키지',
  methodsLabel: '결제 수단',
  noMethods: '해당 국가에서 사용 가능한 결제 수단이 없습니다. 고객지원에 문의해 주세요.',
  payCta: '결제하기',
  policyTitle: '결제 정책',
  policyBody: '정가 상품만 구매할 수 있으며, 결제 승인 후 크레딧이 지급됩니다.',
  refundTitle: '환불 정책',
  refundBody: '환불은 플랫폼 크레딧 구매 규정을 따릅니다.',
  supportTitle: '고객지원',
  supportBody: '결제 실패 시 화면의 주문번호와 함께 고객지원에 회신해 주세요.',
  successTitle: '결제 완료',
  successBody: '검증이 끝나면 잔액에 크레딧이 반영됩니다.',
  failTitle: '결제 실패',
  receiptOrder: '주문번호',
  language: '언어',
}

const JA: CustomerPayMessages = {
  ...EN,
  title: '安全なクレジット決済',
  loginCta: 'ログインして続行',
  wrongAccount: 'このリンクは別の会員向けです。正しいアカウントでログインしてください。',
  linkExpired: 'この決済リンクは期限切れです。',
  linkRevoked: 'この決済リンクは無効です。',
  linkUsed: 'この決済リンクは使用済みです。',
  featureOff: '個人決済リンクは現在利用できません。',
  memberLabel: 'アカウント',
  balanceLabel: '現在の残高',
  packagesLabel: 'クレジットパッケージ',
  methodsLabel: '決済方法',
  noMethods: '利用可能な決済方法がありません。サポートへお問い合わせください。',
  payCta: '支払う',
  policyTitle: '決済ポリシー',
  policyBody: '定価商品のみ。決済確認後にクレジットが付与されます。',
  refundTitle: '返金ポリシー',
  refundBody: 'プラットフォームの購入規定に従います。',
  supportTitle: 'サポート',
  supportBody: '失敗時は注文番号を添えてサポートへご連絡ください。',
  successTitle: '決済完了',
  successBody: '確認後に残高へ反映されます。',
  failTitle: '決済失敗',
  receiptOrder: '注文番号',
  language: '言語',
}

const MN: CustomerPayMessages = { ...EN, title: 'Найдвартай кредит төлбөр', loginCta: 'Нэвтрэх', payCta: 'Төлөх' }
const KM: CustomerPayMessages = { ...EN, title: 'ការទូទាត់ឥណទានសុវត្ថិភាព', loginCta: 'ចូលគណនី', payCta: 'ទូទាត់' }
const UZ: CustomerPayMessages = { ...EN, title: 'Xavfsiz kredit to‘lovi', loginCta: 'Kirish', payCta: 'To‘lash' }
const ZH_CN: CustomerPayMessages = { ...EN, title: '安全积分支付', loginCta: '登录后继续', payCta: '付款' }
const ZH_TW: CustomerPayMessages = { ...EN, title: '安全點數付款', loginCta: '登入後繼續', payCta: '付款' }

export const CUSTOMER_PAY_MESSAGES: Record<CustomerPayLocale, CustomerPayMessages> = {
  en: EN,
  ko: KO,
  mn: MN,
  km: KM,
  uz: UZ,
  'zh-CN': ZH_CN,
  'zh-TW': ZH_TW,
  ja: JA,
}

export function resolveCustomerPayLocale(input: string | null | undefined): CustomerPayLocale {
  if (!input) return 'en'
  if (input in CUSTOMER_PAY_MESSAGES) return input as CustomerPayLocale
  return 'en'
}