import { apiClient } from './client'
import { apiFetch, ApiFetchError } from './apiFetch'

/**
 * 결제 콜백은 Spring `@ResponseStatus(NO_CONTENT)` → **204**.
 * 표준 `fetch`에서는 204도 `res.ok === true` 이지만, 프록시/커스텀 스택에서 `ok`만 믿지 않고 **204를 명시 성공**으로 둔다.
 */
async function assertPaymentCallbackOk(res: Response): Promise<void> {
  if (res.ok || res.status === 204) {
    return
  }
  const text = await res.text()
  throw new ApiFetchError(res.status, text, res.url)
}

export type CreditBalance = {
  balance: number
  freeRemaining?: number
  paidRemaining?: number
  unclassifiedRemaining?: number
  allocationPolicy?: string
  ledgerClosingBalance?: number | null
  ledgerAmountSum?: number
  ledgerMatchesWallet?: boolean
}

/** GET /api/credits/public/policies/{key} — 비로그인 허용 */
export type CreditPolicyPublic = {
  policyKey: string
  cost: number
  active: boolean
  applicationPaymentMode?: 'FREE' | 'CREDIT' | string
  applicationFeeCredits?: number
  /** 서버 전역 지원비. 정수 USD. */
  applicationFeeUsd?: number
}

export function wholeUsd(value: unknown): number | null {
  if (typeof value !== 'number' || !Number.isInteger(value) || value < 0) return null
  return value
}

/** 클라이언트가 금액을 만들지 않는다. 서버 USD가 있으면 그 정수만 쓴다. */
export function resolveApplicationFeeUsd(snapshot?: {
  applicationFeeUsd?: number
  applicationFeeCredits?: number
  cost?: number
} | null): number {
  const usd = wholeUsd(snapshot?.applicationFeeUsd)
  if (usd != null) return usd
  const credits = wholeUsd(snapshot?.applicationFeeCredits)
  if (credits != null) return credits
  const cost = wholeUsd(snapshot?.cost)
  return cost ?? 0
}

/** 차감 비교는 서버가 내려준 크레딧 수량이다. 없는 응답에서만 USD/cost 로 대체한다. */
export function resolveApplicationFeeCredits(snapshot?: {
  applicationFeeUsd?: number
  applicationFeeCredits?: number
  cost?: number
} | null): number {
  const credits = wholeUsd(snapshot?.applicationFeeCredits)
  if (credits != null) return credits
  const usd = wholeUsd(snapshot?.applicationFeeUsd)
  if (usd != null) return usd
  const cost = wholeUsd(snapshot?.cost)
  return cost ?? 0
}

export type CreditRuntimePublic = {
  applicationPaymentMode: 'FREE' | 'CREDIT' | string
  applicationFeeCredits: number
  applicationFeeUsd: number
  signupCreditEnabled: boolean
  signupCreditAmount: number
}

/** 공개 조회 허용 정책 키 (백엔드와 동일) */
export const CREDIT_POLICY_AUDITION_APPLY = 'AUDITION_APPLY' as const

export type CreditTransactionItem = {
  id: string
  userId: string
  amount: number
  type: string
  reason: string
  referenceId: string | null
  grantedBy?: string | null
  note?: string | null
  beforeBalance?: number | null
  afterBalance?: number | null
  createdAt: string
}

export type CreditPackageCatalogItem = {
  id: string
  name: string
  description?: string | null
  price: number
  currency?: string
  credits: number
  bonusCredits: number
  featured?: boolean
  tossEnabled?: boolean
  paypalEnabled?: boolean
}

export type CreditsTransactionPage = {
  content: CreditTransactionItem[]
  totalElements: number
  totalPages: number
  size: number
  number: number
}

export type PreparePaymentResult = {
  orderNo: string
  /** 하위 호환 */
  orderId: string
  packageId: string
  packageName: string
  /** USD 달러 */
  amount: number
  /** Stripe smallest unit ( cents ) */
  stripeAmountCents?: number
  credits: number
  bonusCredits: number
  currency: string
  status: string
  message: string
  redirectUrl?: string
  provider?: string
  clientKey?: string
  tossAmount?: number
  orderName?: string
  successUrl?: string
  failUrl?: string
  variantKey?: string
  tossMethod?: string
  foreignEasyPayProvider?: string
}

export type CreditOrderSummary = {
  orderNo: string
  status: string
  provider: string
  /** USD 달러 */
  amount: number
  currency: string
  credits: number
  bonusCredits: number
  packageId: string
  packageName: string
  paidAt?: string | null
  failReason?: string | null
  createdAt: string
}

/** 목 결제 UI 노출 여부 (미설정 시 true 로 간주해 개발 편의) */
export function isMockPaymentUiEnabled(): boolean {
  const v = process.env.NEXT_PUBLIC_CREDIT_MOCK_PAYMENT
  if (v === undefined || v === '') return true
  return v === 'true' || v === '1'
}

export const creditsApi = {
  getPublicPolicy: async (policyKey: string): Promise<CreditPolicyPublic> => {
    const { data } = await apiClient.get<CreditPolicyPublic>(
      `/credits/public/policies/${encodeURIComponent(policyKey)}`
    )
    return data
  },

  getPublicRuntime: async (): Promise<CreditRuntimePublic> => {
    const { data } = await apiClient.get<CreditRuntimePublic>('/credits/public/runtime')
    return data
  },

  getCheckoutHints: async (): Promise<{ enabled: boolean; environment: string; currency: string }> => {
    const { data } = await apiClient.get<{ enabled: boolean; environment: string; currency: string }>(
      '/payments/public/checkout-hints'
    )
    return data
  },

  getBalance: async (): Promise<CreditBalance> => {
    const { data } = await apiClient.get<CreditBalance>('/credits/balance')
    return data
  },

  getTransactions: async (
    page = 0,
    size = 20,
    type?: string
  ): Promise<CreditsTransactionPage> => {
    const { data } = await apiClient.get<CreditsTransactionPage>('/credits/transactions', {
      params: { page, size, type: type?.trim() || undefined },
    })
    return data
  },

  listPackages: async (): Promise<CreditPackageCatalogItem[]> => {
    const { data } = await apiClient.get<CreditPackageCatalogItem[]>('/credit-packages')
    return data
  },

  getPackage: async (id: string): Promise<CreditPackageCatalogItem> => {
    const { data } = await apiClient.get<CreditPackageCatalogItem>(`/credit-packages/${encodeURIComponent(id)}`)
    return data
  },

  getCheckoutSession: async (orderNo: string): Promise<PreparePaymentResult> => {
    const { data } = await apiClient.get<PreparePaymentResult>(
      `/credits/orders/${encodeURIComponent(orderNo)}/checkout`
    )
    return data
  },

  getOrder: async (orderNo: string): Promise<CreditOrderSummary> => {
    const { data } = await apiClient.get<CreditOrderSummary>(`/credits/orders/${encodeURIComponent(orderNo)}`)
    return data
  },

  preparePayment: async (packageId: string, provider = 'MOCK'): Promise<PreparePaymentResult> => {
    const { data } = await apiClient.post<PreparePaymentResult>('/credits/prepare-payment', {
      packageId,
      provider,
    })
    return data
  },

  /**
   * Spring `POST /api/payments/callback/success` — 주문 PAID 전이 + 크레딧 지급(백엔드 단일 진실).
   * Next.js Route Handler/Prisma로 중복 구현하지 말 것.
   */
  paymentSuccessCallback: async (body: {
    orderNo: string
    providerTxId?: string
    payload?: Record<string, unknown> | null
  }): Promise<void> => {
    const res = await apiFetch('/payments/callback/success', {
      method: 'POST',
      body: JSON.stringify({
        orderNo: body.orderNo,
        providerTxId: body.providerTxId ?? null,
        payload: body.payload ?? null,
      }),
    })
    await assertPaymentCallbackOk(res)
  },

  /** Spring `POST /api/payments/callback/fail` */
  paymentFailCallback: async (body: {
    orderNo: string
    reason?: string
    payload?: Record<string, unknown> | null
  }): Promise<void> => {
    const res = await apiFetch('/payments/callback/fail', {
      method: 'POST',
      body: JSON.stringify({
        orderNo: body.orderNo,
        reason: body.reason ?? null,
        payload: body.payload ?? null,
      }),
    })
    await assertPaymentCallbackOk(res)
  },

  confirmToss: async (body: {
    paymentKey: string
    orderId: string
    amount: number
  }): Promise<CreditOrderSummary> => {
    const { data } = await apiClient.post<CreditOrderSummary>('/payments/toss/confirm', body)
    return data
  },

  listPaymentMethods: async (paymentCountry: string): Promise<PaymentMethodOffer[]> => {
    const { data } = await apiClient.get<PaymentMethodOffer[]>('/payments/methods', { params: { paymentCountry } })
    return data
  },

  quotePayment: async (body: {
    packageId: string
    paymentCountry: string
    providerId: string
    methodCode: string
  }): Promise<PaymentQuote> => {
    const { data } = await apiClient.post<PaymentQuote>('/payments/quote', body)
    return data
  },

  createPaymentOrder: async (body: {
    packageId: string
    paymentCountry: string
    providerId: string
    methodCode: string
    idempotencyKey: string
  }): Promise<PaymentOrderView> => {
    const { data } = await apiClient.post<PaymentOrderView>('/payments/orders', body)
    return data
  },

  confirmPaymentOrder: async (
    orderNo: string,
    body: { scenario?: string; chargeAmountMinor: number; paymentKey?: string }
  ): Promise<PaymentOrderView> => {
    const { data } = await apiClient.post<PaymentOrderView>(`/payments/orders/${encodeURIComponent(orderNo)}/confirm`, body)
    return data
  },

  cancelPaymentOrder: async (orderNo: string): Promise<PaymentOrderView> => {
    const { data } = await apiClient.post<PaymentOrderView>(`/payments/orders/${encodeURIComponent(orderNo)}/cancel`)
    return data
  },

  myPaymentOrders: async (): Promise<PaymentOrderView[]> => {
    const { data } = await apiClient.get<PaymentOrderView[]>('/payments/orders/mine')
    return data
  },

  getPaymentOrder: async (orderNo: string): Promise<PaymentOrderView> => {
    const { data } = await apiClient.get<PaymentOrderView>(`/payments/orders/${encodeURIComponent(orderNo)}`)
    return data
  },
}

export type PaymentMethodOffer = {
  id: string
  providerId: string
  providerName: string
  methodCode: string
  paymentCountry: string
  merchantCountry: string
  currency: string
  environment: string
}

export type PaymentQuote = {
  credits: number
  chargeCurrency: string
  chargeAmountMinor: number
  scale: number
  fxRate: string
  providerId: string
  methodCode: string
  paymentCountry: string
  merchantCountry: string
  environment: string
}

export type PaymentOrderView = {
  orderNo: string
  status: string
  providerId: string | null
  provider: string
  methodCode: string | null
  environment: string | null
  paymentCountry: string | null
  credits: number
  chargeCurrency: string | null
  chargeAmountMinor: number | null
  scale: number | null
  fxRate: string | null
  refundedMinor: number
  refundedCredits: number
  failReason: string | null
  clientKey?: string | null
  redirectPath?: string | null
}
