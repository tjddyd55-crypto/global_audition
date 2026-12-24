import { apiClient } from './client'

export type CreditPolicyRow = {
  key: string
  cost: number
  active: boolean
  updatedAt: string
}

export type CreditPackageRow = {
  id: string
  name: string
  price: number
  credits: number
  bonusCredits: number
  active: boolean
  sortOrder: number
  createdAt?: string
  updatedAt: string
  productCode?: string | null
  description?: string | null
  featured?: boolean
  saleStartsAt?: string | null
  saleEndsAt?: string | null
  tossEnabled?: boolean
  paypalEnabled?: boolean
  personalLinkEnabled?: boolean
  countryCodes?: string[]
}

export type CreditPackageWrite = {
  name: string
  price: number
  credits: number
  bonusCredits: number
  active: boolean
  sortOrder?: number
  description?: string | null
  productCode?: string | null
  featured?: boolean
  saleStartsAt?: string | null
  saleEndsAt?: string | null
  clearSaleWindow?: boolean
  tossEnabled?: boolean
  paypalEnabled?: boolean
  personalLinkEnabled?: boolean
  countryCodes?: string[]
}

export type UserCreditLookup = {
  userId: string
  nickname: string
  email: string
  balance: number
  name?: string | null
  accountStatus?: string
  createdAt?: string
}

export type CreditTransactionRow = {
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

export type AdminLogEntry = {
  id: string
  adminId: string
  action: string
  targetType: string
  targetId: string | null
  payload: Record<string, unknown>
  createdAt: string
}

export type PaymentOrderAdminRow = {
  id: string
  orderNo: string
  userId: string
  packageId: string
  provider: string
  amount: number
  currency: string
  status: string
  credits: number
  bonusCredits: number
  paidAt?: string | null
  providerTxId?: string | null
  failReason?: string | null
  createdAt: string
  updatedAt: string
}

export type SpringPage<T> = {
  content: T[]
  totalElements: number
  totalPages: number
  size: number
  number: number
}

/** 백엔드 GRANT reason 허용 값 */
export const CREDIT_GRANT_REASONS = ['ADMIN_GRANT', 'EVENT_REWARD', 'PROMOTION'] as const

export type CreditGrantReason = (typeof CREDIT_GRANT_REASONS)[number]

/** 단일/대량 지급 공통 상한 (백엔드와 동일) */
export const MAX_CREDIT_GRANT_AMOUNT = 10_000

export type TranslationQuotaPolicyView = {
  autoTranslationEnabled: boolean
  activeTranslationTargets: string[]
  autoTranslationTargetCount: number
  viewingDefault: string
  agencyUiLocale: string
  superAdminUiLocale: string
  publicSelector: string[]
  uiLocales: string[]
  globalMonthlyCostMicroUsd: number
  adminGlobalDailyBilledCharacters: number
  adminGlobalMonthlyBilledCharacters: number
  adminUserDailyBilledCharacters: number
  adminUserMonthlyBilledCharacters: number
  adminAgencyDailyBilledCharacters: number
  adminAgencyMonthlyBilledCharacters: number
  adminAuditionForceCooldownSeconds: number
  adminAuditionForceMaxPerDay: number
  adminAgencyForceMaxPerDay: number
  ceilingGlobalDailyBilledCharacters: number
  ceilingGlobalMonthlyBilledCharacters: number
  ceilingUserDailyBilledCharacters: number
  ceilingUserMonthlyBilledCharacters: number
  ceilingAgencyDailyBilledCharacters: number
  ceilingAgencyMonthlyBilledCharacters: number
  ceilingAuditionForceCooldownSeconds: number
  ceilingAuditionForceMaxPerDay: number
  ceilingAgencyForceMaxPerDay: number
  effectiveGlobalDailyBilledCharacters: number
  effectiveGlobalMonthlyBilledCharacters: number
  effectiveUserDailyBilledCharacters: number
  effectiveUserMonthlyBilledCharacters: number
  effectiveAgencyDailyBilledCharacters: number
  effectiveAgencyMonthlyBilledCharacters: number
  effectiveAuditionForceCooldownSeconds: number
  effectiveAuditionForceMaxPerDay: number
  effectiveAgencyForceMaxPerDay: number
  usageDailyBilledCharacters: number
  usageMonthlyBilledCharacters: number
  estimatedCostMicroUsd: number
  remainingDailyCharacters: number | null
  remainingMonthlyCharacters: number | null
  overDailyLimit: boolean
  overMonthlyLimit: boolean
  usageMonth: string
  updatedAt?: string | null
}

export type TranslationQuotaPolicyPatch = Partial<{
  autoTranslationEnabled: boolean
  globalDailyBilledCharacters: number
  globalMonthlyBilledCharacters: number
  userDailyBilledCharacters: number
  userMonthlyBilledCharacters: number
  agencyDailyBilledCharacters: number
  agencyMonthlyBilledCharacters: number
  auditionForceCooldownSeconds: number
  auditionForceMaxPerDay: number
  agencyForceMaxPerDay: number
}>

export const superAdminApi = {
  listCreditPolicies: async (): Promise<CreditPolicyRow[]> => {
    const { data } = await apiClient.get<CreditPolicyRow[]>('/admin/credit-policies')
    return data
  },

  patchCreditPolicy: async (
    policyKey: string,
    body: { cost?: number; active?: boolean }
  ): Promise<CreditPolicyRow> => {
    const { data } = await apiClient.patch<CreditPolicyRow>(`/admin/credit-policies/${encodeURIComponent(policyKey)}`, body)
    return data
  },

  getApplicationFee: async (): Promise<{ amountUsd: number; creditQuantity: number; updatedAt?: string; updatedBy?: string | null }> => {
    const { data } = await apiClient.get('/admin/application-fee')
    return data
  },

  patchApplicationFee: async (amountUsd: number) => {
    const { data } = await apiClient.patch('/admin/application-fee', { amountUsd })
    return data as { amountUsd: number }
  },

  listApplicationFeeHistory: async () => {
    const { data } = await apiClient.get<
      { id: string; oldAmountUsd: number; newAmountUsd: number; changedBy?: string | null; changedAt: string; source: string }[]
    >('/admin/application-fee/history')
    return data
  },

  getTranslationSettings: async () => {
    const { data } = await apiClient.get<{
      provider: string
      activeProvider: string
      endpointUrl?: string | null
      model?: string | null
      apiKeyConfigured: boolean
      openAiState: string
      googleProjectId?: string | null
      googleLocation?: string | null
      googleModel?: string | null
      googleCredentialsConfigured: boolean
      googleState: string
      googleCostMicroUsdPerMillion?: number | null
      effectiveGoogleMicroUsdPerMillion: number
      state: string
    }>('/admin/translation-settings')
    return data
  },

  patchTranslationSettings: async (body: {
    activeProvider?: string
    endpointUrl?: string
    model?: string
    apiKey?: string
    googleProjectId?: string
    googleLocation?: string
    googleModel?: string
    googleCredentialsJson?: string
    googleCostMicroUsdPerMillion?: number
  }) => {
    const { data } = await apiClient.patch('/admin/translation-settings', body)
    return data as { state: string; apiKeyConfigured: boolean; googleCredentialsConfigured: boolean }
  },

  testGoogleTranslation: async () => {
    const { data } = await apiClient.post<{
      state: string
      errorCode?: string | null
      calledProvider: boolean
    }>('/admin/translation-settings/google/connection-test')
    return data
  },

  googleTranslationLanguages: async () => {
    const { data } = await apiClient.get<{
      state: string
      errorCode?: string | null
      calledProvider: boolean
      languageCodes?: string[]
      koreanSupported: boolean
      englishSupported: boolean
      mongolianSupported: boolean
      khmerSupported?: boolean
      uzbekSupported?: boolean
    }>('/admin/translation-settings/google/languages')
    return data
  },

  translationPolicy: async () => {
    const { data } = await apiClient.get<TranslationQuotaPolicyView>('/admin/translation-settings/policy')
    return data
  },

  patchTranslationQuotaPolicy: async (body: TranslationQuotaPolicyPatch) => {
    const { data } = await apiClient.patch<TranslationQuotaPolicyView>('/admin/translation-settings/policy', body)
    return data
  },

  translationErrors: async () => {
    const { data } = await apiClient.get<
      { contentType: string; locale: string; status: string; errorCode?: string | null; startedAt?: string | null }[]
    >('/admin/translation-settings/errors')
    return data
  },

  translationQueue: async () => {
    const { data } = await apiClient.get<{
      byStatus: Record<string, number>
      deferredPending: number
      deferredBy: Record<string, number>
      oldestActiveCreatedAt: string | null
      recentFailed: { id: string; contentType: string; contentId: string; locale: string; errorCode?: string | null; attemptCount: number; maxAttempts: number; finishedAt?: string | null }[]
    }>('/admin/translation-settings/queue')
    return data
  },

  retryFailedTranslations: async (limit = 50) => {
    const { data } = await apiClient.post<{ requeued: number }>('/admin/translation-settings/queue/retry-failed', null, {
      params: { limit },
    })
    return data
  },

  translationUsage: async (month?: string) => {
    const { data } = await apiClient.get<{
      month: string
      attempts: number
      billedCharacters: number
      estimatedCostMicroUsd: number
      providers: { provider: string; attempts: number; billedCharacters: number; estimatedCostMicroUsd: number }[]
    }>('/admin/translation-settings/usage', { params: month ? { month } : {} })
    return data
  },

  listCreditPackages: async (): Promise<CreditPackageRow[]> => {
    const { data } = await apiClient.get<CreditPackageRow[]>('/admin/credit-packages')
    if (!Array.isArray(data)) throw new Error('Invalid credit package list response')
    return data
  },

  createCreditPackage: async (body: CreditPackageWrite): Promise<CreditPackageRow> => {
    const { data } = await apiClient.post<CreditPackageRow>('/admin/credit-packages', body)
    return data
  },

  updateCreditPackage: async (id: string, body: CreditPackageWrite): Promise<CreditPackageRow> => {
    const { data } = await apiClient.put<CreditPackageRow>(`/admin/credit-packages/${id}`, body)
    return data
  },

  deleteCreditPackage: async (id: string): Promise<void> => {
    await apiClient.delete(`/admin/credit-packages/${id}`)
  },

  reconcileCreditCatalog: async () => {
    const { data } = await apiClient.post<{ inserted: number; reconciled: number; deactivated: number }>(
      '/admin/credit-packages/reconcile-catalog',
    )
    return data
  },

  creditPurchasePolicy: async () => {
    const { data } = await apiClient.get<{
      minCreditPurchase: number
      customerPaymentLinkTtlHours: number
      updatedAt?: string | null
      updatedBy?: string | null
    }>('/admin/credit-packages/purchase-policy')
    return data
  },

  updateCreditPurchasePolicy: async (body: { minCreditPurchase: number; customerPaymentLinkTtlHours: number }) => {
    const { data } = await apiClient.put('/admin/credit-packages/purchase-policy', body)
    return data
  },

  storeFeePolicies: async () => {
    const { data } = await apiClient.get<Array<{
      platform: string
      feeRateBps: number | null
      programStatus: string
      confirmed: boolean
      notes?: string | null
      usedAsSettlementFee: boolean
      changesStorePrice: boolean
    }>>('/admin/credit-packages/store-fee-policies')
    return data
  },

  updateStoreFeePolicy: async (
    platform: string,
    body: { feeRateBps: number | null; programStatus: string; notes?: string },
  ) => {
    const { data } = await apiClient.put(`/admin/credit-packages/store-fee-policies/${platform}`, body)
    return data
  },

  creditPackageHistory: async (id: string) => {
    const { data } = await apiClient.get<Array<{ id: string; adminId: string; action: string; at: string; payload: unknown }>>(
      `/admin/credit-packages/${id}/history`,
    )
    return data
  },

  creditPackageEconomics: async (id: string) => {
    const { data } = await apiClient.get<Record<string, unknown>>(`/admin/credit-packages/${id}/economics`)
    return data
  },

  lookupUser: async (q: string): Promise<UserCreditLookup> => {
    const { data } = await apiClient.get<UserCreditLookup>('/admin/users/lookup', { params: { q } })
    return data
  },

  /** GET /api/admin/users — SUPER_ADMIN, 페이지네이션 (백엔드 Spring Page) */
  listUsersWithCredits: async (params: {
    q?: string
    page?: number
    size?: number
  }): Promise<SpringPage<UserCreditLookup>> => {
    const { data } = await apiClient.get<SpringPage<UserCreditLookup>>('/admin/users', {
      params: {
        q: params.q?.trim() || undefined,
        page: params.page ?? 0,
        size: params.size ?? 50,
      },
    })
    return data
  },

  adjustCredits: async (body: {
    userId?: string
    email?: string
    amount: number
    note: string
  }): Promise<{ userId: string; balanceAfter: number }> => {
    const { data } = await apiClient.post<{ userId: string; balanceAfter: number }>('/admin/credits/adjust', body)
    return data
  },

  /** 운영자 선물 지급 (type: GRANT) */
  grantCredits: async (body: {
    userId: string
    amount: number
    reason: CreditGrantReason
    note?: string
  }): Promise<{ userId: string; balanceAfter: number }> => {
    const { data } = await apiClient.post<{ userId: string; balanceAfter: number }>('/admin/credits/grant', {
      userId: body.userId,
      amount: body.amount,
      reason: body.reason,
      note: body.note || undefined,
    })
    return data
  },

  grantCreditsBulk: async (body: {
    condition: { country?: string; createdAfter?: string }
    amount: number
    reason: CreditGrantReason
    note?: string
  }): Promise<{ affectedUsers: number; totalCreditsGranted: number }> => {
    const { data } = await apiClient.post<{ affectedUsers: number; totalCreditsGranted: number }>(
      '/admin/credits/grant/bulk',
      { ...body, note: body.note || undefined }
    )
    return data
  },

  listAdminLogs: async (params: {
    adminId?: string
    action?: string
    from?: string
    to?: string
    page?: number
    size?: number
  }): Promise<SpringPage<AdminLogEntry>> => {
    const { data } = await apiClient.get<SpringPage<AdminLogEntry>>('/admin/logs', {
      params: {
        adminId: params.adminId || undefined,
        action: params.action || undefined,
        from: params.from || undefined,
        to: params.to || undefined,
        page: params.page ?? 0,
        size: params.size ?? 50,
      },
    })
    return data
  },

  patchAdminUser: async (
    userId: string,
    body: Partial<{ nickname: string; name: string; bio: string; profileImageUrl: string; countryCode: string }>
  ): Promise<unknown> => {
    const { data } = await apiClient.patch(`/admin/users/${userId}`, body)
    return data
  },

  listCreditTransactions: async (params: {
    userId?: string
    type?: string
    referenceId?: string
    from?: string
    to?: string
    page?: number
    size?: number
  }): Promise<SpringPage<CreditTransactionRow>> => {
    const { data } = await apiClient.get<SpringPage<CreditTransactionRow>>('/admin/transactions', {
      params: {
        userId: params.userId || undefined,
        type: params.type || undefined,
        referenceId: params.referenceId?.trim() || undefined,
        from: params.from || undefined,
        to: params.to || undefined,
        page: params.page ?? 0,
        size: params.size ?? 50,
      },
    })
    return data
  },

  listPaymentOrders: async (params: {
    userId?: string
    status?: string
    page?: number
    size?: number
  }): Promise<SpringPage<PaymentOrderAdminRow>> => {
    const { data } = await apiClient.get<SpringPage<PaymentOrderAdminRow>>('/admin/payment-orders', {
      params: {
        userId: params.userId?.trim() || undefined,
        status: params.status?.trim() || undefined,
        page: params.page ?? 0,
        size: params.size ?? 50,
      },
    })
    return data
  },

  listRecoveryRequests: async (params: {
    status?: string
    page?: number
    size?: number
  }): Promise<SpringPage<RecoveryRequestAdminRow>> => {
    const { data } = await apiClient.get<SpringPage<RecoveryRequestAdminRow>>('/admin/recovery-requests', {
      params: {
        status: params.status?.trim() || undefined,
        page: params.page ?? 0,
        size: params.size ?? 50,
      },
    })
    return data
  },

  reissueRecoveryCode: async (
    id: string,
  ): Promise<{ recoveryCode: string; accountIdentifier: string }> => {
    const { data } = await apiClient.post<unknown>(`/admin/recovery-requests/${id}/reissue`)
    return unwrapAdminData<{ recoveryCode: string; accountIdentifier: string }>(data)
  },

  rejectRecoveryRequest: async (id: string): Promise<RecoveryRequestAdminRow> => {
    const { data } = await apiClient.post<unknown>(`/admin/recovery-requests/${id}/reject`)
    return unwrapAdminData<RecoveryRequestAdminRow>(data)
  },

  getPaymentSettings: async (): Promise<PaymentSettingsAdmin> => {
    const { data } = await apiClient.get<PaymentSettingsAdmin>('/admin/payment-settings')
    return data
  },

  patchPaymentSettings: async (body: PaymentSettingsPatch): Promise<PaymentSettingsAdmin> => {
    const { data } = await apiClient.patch<PaymentSettingsAdmin>('/admin/payment-settings', body)
    return data
  },

  listIapProducts: async (): Promise<IapProductAdminRow[]> => {
    const { data } = await apiClient.get<IapProductAdminRow[]>('/admin/iap/products')
    return data
  },

  upsertIapProduct: async (body: IapProductAdminUpsert): Promise<IapProductAdminRow> => {
    const { data } = await apiClient.put<IapProductAdminRow>('/admin/iap/products', body)
    return data
  },

  iapStoreConnection: async (): Promise<{ googleConfigured: boolean; appleConfigured: boolean }> => {
    const { data } = await apiClient.get<{ googleConfigured: boolean; appleConfigured: boolean }>('/admin/iap/connection')
    return data
  },

  iapDashboard: async (): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.get<Record<string, unknown>>('/admin/iap/dashboard')
    return data
  },

  iapSettlementFacts: async (limit = 50) => {
    const { data } = await apiClient.get<IapSettlementFactRow[]>('/admin/iap/settlement-facts', {
      params: { limit },
    })
    return data
  },

  iapRefunds: async () => {
    const { data } = await apiClient.get<IapRefundAdminRow[]>('/admin/iap/refunds')
    return data
  },

  iapPendingConsumes: async () => {
    const { data } = await apiClient.get<IapPendingConsumeRow[]>('/admin/iap/pending-consumes')
    return data
  },

  iapReverifyOrder: async (orderNo: string) => {
    const { data } = await apiClient.post<Record<string, unknown>>(`/admin/iap/orders/${encodeURIComponent(orderNo)}/reverify`)
    return data
  },

  listPaymentProviders: async (): Promise<PaymentProviderAdmin[]> => {
    const { data } = await apiClient.get<PaymentProviderAdmin[]>('/admin/payment-providers')
    return data
  },

  testProviderConnection: async (id: string): Promise<{ providerId: string; result: string }> => {
    const { data } = await apiClient.post<{ providerId: string; result: string }>(
      `/admin/payment-providers/${encodeURIComponent(id)}/connection-test`
    )
    return data
  },

  listFxRates: async (currency: string): Promise<PaymentFxAdmin[]> => {
    const { data } = await apiClient.get<PaymentFxAdmin[]>('/admin/payment-providers/fx', { params: { currency } })
    return data
  },

  addFxRate: async (body: {
    chargeCurrency: string
    rate: string
    basis: string
    roundingMode: string
    effectiveFrom: string
  }): Promise<{ id: string }> => {
    const { data } = await apiClient.post<{ id: string }>('/admin/payment-providers/fx', {
      ...body,
      rate: body.rate,
    })
    return data
  },

  listPaymentCountryMethods: async (): Promise<PaymentCountryMethodAdmin[]> => {
    const { data } = await apiClient.get<PaymentCountryMethodAdmin[]>('/admin/payment-providers/methods')
    return data
  },

  rotatePaymentSecret: async (
    id: string,
    body: {
      environment: 'TEST' | 'LIVE'
      clientKey?: string
      clientId?: string
      secret?: string
      merchantId?: string
      webhookSecret?: string
    }
  ): Promise<PaymentCredentialView> => {
    const { data } = await apiClient.post<PaymentCredentialView>(
      `/admin/payment-providers/${encodeURIComponent(id)}/secrets`,
      body
    )
    return data
  },

  viewPaymentCredential: async (id: string, environment: 'TEST' | 'LIVE'): Promise<PaymentCredentialView> => {
    const { data } = await apiClient.get<PaymentCredentialView>(
      `/admin/payment-providers/${encodeURIComponent(id)}/secrets`,
      { params: { environment } }
    )
    return data
  },

  searchPaymentOrders: async (params: {
    q?: string
    environment?: string
    status?: string
    from?: string
    to?: string
  }): Promise<PaymentOrderAdmin[]> => {
    const { data } = await apiClient.get<PaymentOrderAdmin[]>('/admin/payment-providers/orders', { params })
    return data
  },

  paymentOrderDetail: async (orderNo: string): Promise<PaymentOrderDetail> => {
    const { data } = await apiClient.get<PaymentOrderDetail>(
      `/admin/payment-providers/orders/${encodeURIComponent(orderNo)}`
    )
    return data
  },

  listPaymentRefunds: async (): Promise<PaymentRefundAdmin[]> => {
    const { data } = await apiClient.get<PaymentRefundAdmin[]>('/admin/payment-providers/refunds')
    return data
  },

  refundPaymentOrder: async (
    orderNo: string,
    body: { amountMinor: number; idempotencyKey: string }
  ): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.post<Record<string, unknown>>(
      `/admin/payment-providers/orders/${encodeURIComponent(orderNo)}/refund`,
      body
    )
    return data
  },

  listPaymentWebhooks: async (): Promise<PaymentWebhookAdmin[]> => {
    const { data } = await apiClient.get<PaymentWebhookAdmin[]>('/admin/payment-providers/webhooks')
    return data
  },

  listPaymentErrors: async (): Promise<PaymentErrorAdmin[]> => {
    const { data } = await apiClient.get<PaymentErrorAdmin[]>('/admin/payment-providers/errors')
    return data
  },

  reprocessPaymentError: async (errorId: string, scenario: string): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.post<Record<string, unknown>>(
      `/admin/payment-providers/errors/${encodeURIComponent(errorId)}/reprocess`,
      { scenario }
    )
    return data
  },

  resolvePaymentError: async (errorId: string, reason: string): Promise<{ id: string; processStatus: string }> => {
    const { data } = await apiClient.post<{ id: string; processStatus: string }>(
      `/admin/payment-providers/errors/${encodeURIComponent(errorId)}/resolve`,
      { reason }
    )
    return data
  },

  lookupPaymentTestUser: async (email: string): Promise<PaymentTestUser> => {
    const { data } = await apiClient.get<PaymentTestUser>('/admin/payment-providers/test-user', { params: { email } })
    return data
  },

  runPaymentMockTest: async (body: {
    email: string
    packageId: string
    paymentCountry: string
    scenario: 'SUCCESS' | 'FAIL' | 'CANCEL' | 'NETWORK'
  }): Promise<PaymentMockTestResult> => {
    const { data } = await apiClient.post<PaymentMockTestResult>('/admin/payment-providers/mock-test', body)
    return data
  },

  listPaymentAudits: async (): Promise<PaymentAuditAdmin[]> => {
    const { data } = await apiClient.get<PaymentAuditAdmin[]>('/admin/payment-providers/audit')
    return data
  },

  previewTestRevenue: async (params: {
    country: string
    contractId: string
    from: string
    to: string
  }): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.get<Record<string, unknown>>('/admin/payment-providers/test-revenue', { params })
    return data
  },

  testPaymentConnection: async (): Promise<{ result: string; environment: string; connected: boolean; detail?: string | null }> => {
    const { data } = await apiClient.post<{ result: string; environment: string; connected: boolean; detail?: string | null }>(
      '/admin/payment-settings/connection-test'
    )
    return data
  },

  cancelPaymentOrder: async (orderNo: string, reason: string): Promise<unknown> => {
    const { data } = await apiClient.post(`/payments/${encodeURIComponent(orderNo)}/cancel`, { reason })
    return data
  },

  customerPaymentLinkFeature: async (): Promise<{
    envEnabled: boolean
    dbEnabled: boolean
    operational: boolean
  }> => {
    const { data } = await apiClient.get('/admin/customer-payment-links/feature')
    return unwrapAdminData(data)
  },

  patchCustomerPaymentLinkFeature: async (enabled: boolean): Promise<{
    envEnabled: boolean
    dbEnabled: boolean
    operational: boolean
  }> => {
    const { data } = await apiClient.patch('/admin/customer-payment-links/feature', { enabled })
    return unwrapAdminData(data)
  },

  lookupCustomerPaymentMember: async (q: string): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.get('/admin/customer-payment-links/members/lookup', { params: { q } })
    return unwrapAdminData(data)
  },

  listCustomerPaymentLinkHistory: async (page = 0, size = 30): Promise<SpringPage<Record<string, unknown>>> => {
    const { data } = await apiClient.get<SpringPage<Record<string, unknown>>>('/admin/customer-payment-links/history', {
      params: { page, size },
    })
    return data
  },

  issueCustomerPaymentLink: async (body: {
    targetUserId: string
    packageId?: string | null
    allowUserPackageChoice: boolean
    issueReason: string
    supportTicketRef?: string
    validHours?: number
    maxSuccessfulPayments?: number
  }): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.post('/admin/customer-payment-links', body)
    return unwrapAdminData(data)
  },

  revokeCustomerPaymentLink: async (linkId: string): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.post(`/admin/customer-payment-links/${encodeURIComponent(linkId)}/revoke`)
    return unwrapAdminData(data)
  },

  reissueCustomerPaymentLink: async (
    linkId: string,
    body?: {
      packageId?: string | null
      allowUserPackageChoice?: boolean
      issueReason?: string
      supportTicketRef?: string
      validHours?: number
      maxSuccessfulPayments?: number
    }
  ): Promise<Record<string, unknown>> => {
    const { data } = await apiClient.post(
      `/admin/customer-payment-links/${encodeURIComponent(linkId)}/reissue`,
      body ?? {}
    )
    return unwrapAdminData(data)
  },
}

export type IapProductAdminRow = {
  id: string | null
  creditPackageId: string
  googleProductId?: string | null
  appleProductId?: string | null
  googleEnabled: boolean
  appleEnabled: boolean
  sortOrder: number
  active: boolean
  notes?: string | null
  updatedAt?: string
  googleRegistrationStatus?: string | null
  appleRegistrationStatus?: string | null
  androidTargetPriceUsd?: number | null
  iosTargetPriceUsd?: number | null
  targetPriceBasis?: string | null
  priceExample15Usd?: number | null
  priceExample30Usd?: number | null
  examplePriceLabel?: string | null
  androidRecordedPriceAmount?: number | null
  androidRecordedPriceCurrency?: string | null
  iosRecordedPriceAmount?: number | null
  iosRecordedPriceCurrency?: string | null
  recordedPriceLabel?: string | null
  storePriceSynced?: boolean
}

export type IapSettlementFactRow = {
  id: string
  channel: string
  phase: string
  charge_currency?: string | null
  charge_amount_minor?: number | null
  credits_issued?: number | null
  credits_used?: number | null
  store_fee_minor?: number | null
  tax_minor?: number | null
  refund_minor?: number | null
  net_proceeds_minor?: number | null
  hq_share_minor?: number | null
  country_share_minor?: number | null
  fee_source?: string | null
  settlement_country?: string | null
  order_no?: string | null
  environment?: string | null
  updated_at?: string | null
}

export type IapRefundAdminRow = {
  id: string
  channel: string
  eventType: string
  paymentOrderId?: string | null
  creditsRevoked: number
  creditsUnrecoverable: number
  refundAmountMinor?: number | null
  settlementPhase: string
  createdAt: string
}

export type IapPendingConsumeRow = {
  receiptId: string
  channel: string
  consumeStatus: string
  paymentOrderId?: string | null
  storeTransactionId: string
  reprocessAttempts: number
}

export type IapProductAdminUpsert = {
  creditPackageId: string
  googleProductId?: string
  appleProductId?: string
  googleEnabled: boolean
  appleEnabled: boolean
  sortOrder: number
  active: boolean
  notes?: string
  googleRegistrationStatus?: string
  appleRegistrationStatus?: string
  androidTargetPriceUsd?: number | null
  iosTargetPriceUsd?: number | null
  androidRecordedPriceAmount?: number | null
  androidRecordedPriceCurrency?: string
  iosRecordedPriceAmount?: number | null
  iosRecordedPriceCurrency?: string
}

export type PaymentProviderAdmin = {
  id: string
  adapterCode: string
  name: string
  environment: string
  countries: string
  currencies: string
  methods: string
  contractStatus: string
  enabled: boolean
  implemented: boolean
  connectionStatus: string
  operable: boolean
  updatedAt: string
}

export type PaymentFxAdmin = {
  id: string
  baseCurrency: string
  chargeCurrency: string
  rate: string
  basis: string
  roundingMode: string
  effectiveFrom: string
}

export type PaymentCountryMethodAdmin = {
  id: string
  paymentCountry: string
  merchantCountry: string
  providerId: string
  methodCode: string
  currency: string
  enabled: boolean
}

export type PaymentCredentialView = {
  providerId: string
  environment: string
  configured: boolean
  clientKey?: string | null
  clientId?: string | null
  merchantId?: string | null
  secretLast4?: string | null
  webhookLast4?: string | null
  updatedAt?: string
}

export type PaymentOrderAdmin = {
  orderNo: string
  providerId: string | null
  provider: string | null
  environment: string | null
  userId: string
  email: string
  paymentCountry: string | null
  chargeCurrency: string | null
  chargeAmountMinor: number | null
  creditsIssued: number
  status: string
  paidAt: string | null
  createdAt: string
  refundState: string
  refundedMinor: number
  refundedCredits: number
  failReason: string | null
  methodCode: string | null
}

export type PaymentLedgerLine = {
  type: string
  amount: number
  afterBalance: number
  referenceId: string | null
  createdAt: string
}

export type PaymentOrderDetail = {
  order: PaymentOrderAdmin
  ledger: PaymentLedgerLine[]
  refundableMinor: number
  liveRefundAllowed: boolean
}

export type PaymentRefundAdmin = {
  id: string
  orderNo: string
  email: string
  providerId: string | null
  environment: string | null
  chargeCurrency: string | null
  chargeAmountMinor: number | null
  refundedMinor: number
  amountMinor: number
  credits: number
  orderStatus: string
  idempotencyKey: string
  createdAt: string
}

export type PaymentWebhookAdmin = {
  id: string
  providerId: string
  environment: string
  eventId: string
  eventType: string | null
  orderNo: string | null
  signatureValid: boolean
  duplicate: boolean
  status: string
  failureReason: string | null
  reprocessStatus: string
  createdAt: string
}

export type PaymentErrorAdmin = {
  id: string
  orderNo: string | null
  providerId: string | null
  code: string
  message: string
  retryable: boolean
  processStatus: string
  createdAt: string
  resolvedAt?: string | null
  resolutionReason?: string | null
}

export type PaymentTestUser = {
  id: string
  email: string
  role: string
}

export type PaymentMockTestResult = {
  orderNo?: string
  status?: string
  environment?: string | null
  walletBalance?: number
  ledgerClosing?: number | null
  chargeCount?: number
  error?: string
  failReason?: string | null
}

export type PaymentAuditAdmin = {
  id: string
  action: string
  targetId: string | null
  createdAt: string
  summary: string
}

export type PaymentSettingsAdmin = {
  enabled: boolean
  environment: 'TEST' | 'LIVE' | string
  currency: string
  testClientKey?: string | null
  liveClientKey?: string | null
  testSecretMasked?: string | null
  liveSecretMasked?: string | null
  testSecretConfigured: boolean
  liveSecretConfigured: boolean
  foreignCardKrw: boolean
  foreignCurrencyEnabled: boolean
  variantKey?: string | null
  mid?: string | null
  updatedAt?: string
  tossMethod?: string | null
  foreignEasyPayProvider?: string | null
  activationReady?: boolean
}

export type PaymentSettingsPatch = {
  enabled?: boolean
  environment?: 'TEST' | 'LIVE'
  currency?: string
  testClientKey?: string
  liveClientKey?: string
  testSecretKey?: string
  liveSecretKey?: string
  foreignCardKrw?: boolean
  foreignCurrencyEnabled?: boolean
  variantKey?: string
  mid?: string
}

export type RecoveryRequestAdminRow = {
  id: string
  userId?: string | null
  accountIdentifier: string
  requesterName: string
  contact: string
  message?: string | null
  status: 'PENDING' | 'RESOLVED' | 'REJECTED' | string
  reviewedBy?: string | null
  reviewedAt?: string | null
  createdAt: string
  updatedAt?: string
}

function unwrapAdminData<T>(body: unknown): T {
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
