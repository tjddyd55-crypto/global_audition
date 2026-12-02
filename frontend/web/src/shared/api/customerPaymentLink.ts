import { apiClient } from './client'
import { creditsApi, type PaymentMethodOffer, type PaymentOrderView } from './credits'

export type CustomerPaymentLinkBootstrap = {
  featureEnabled: boolean
  linkStatus: string
  expiresAt: string
  allowUserPackageChoice: boolean
  loggedIn: boolean
  memberMatches: boolean
  creditBalance?: number
  memberNickname?: string
  paymentCountry?: string
  packages?: Array<{
    id: string
    name: string
    price: number
    credits: number
    bonusCredits: number
  }>
  fixedPackage?: {
    id: string
    name: string
    price: number
    credits: number
    bonusCredits: number
  }
  blocked?: boolean
  blockReason?: string
  loginRequired?: boolean
}

function unwrap<T>(body: unknown): T {
  if (
    typeof body === 'object' &&
    body !== null &&
    'success' in body &&
    (body as { success: unknown }).success === true &&
    'data' in body
  ) {
    return (body as { data: T }).data
  }
  return body as T
}

export const customerPaymentLinkApi = {
  bootstrap: async (token: string): Promise<CustomerPaymentLinkBootstrap> => {
    const { data } = await apiClient.get(`/customer-payment-links/c/${encodeURIComponent(token)}/bootstrap`)
    return unwrap(data)
  },

  session: async (token: string): Promise<CustomerPaymentLinkBootstrap> => {
    const { data } = await apiClient.get(`/customer-payment-links/c/${encodeURIComponent(token)}/session`)
    return unwrap(data)
  },

  createOrder: async (
    token: string,
    body: {
      packageId?: string
      paymentCountry: string
      providerId: string
      methodCode: string
      idempotencyKey?: string
    }
  ): Promise<PaymentOrderView> => {
    const { data } = await apiClient.post(`/customer-payment-links/c/${encodeURIComponent(token)}/orders`, body)
    return unwrap(data)
  },

  confirm: async (
    token: string,
    orderNo: string,
    body: { scenario: string; chargeAmountMinor: number; paymentKey?: string | null }
  ): Promise<PaymentOrderView & { linkStatus?: string }> => {
    const { data } = await apiClient.post(
      `/customer-payment-links/c/${encodeURIComponent(token)}/orders/${encodeURIComponent(orderNo)}/confirm`,
      body
    )
    return unwrap(data)
  },

  cancel: async (token: string, orderNo: string): Promise<PaymentOrderView> => {
    const { data } = await apiClient.post(
      `/customer-payment-links/c/${encodeURIComponent(token)}/orders/${encodeURIComponent(orderNo)}/cancel`
    )
    return unwrap(data)
  },

  listMethods: async (paymentCountry: string): Promise<PaymentMethodOffer[]> =>
    creditsApi.listPaymentMethods(paymentCountry),
}