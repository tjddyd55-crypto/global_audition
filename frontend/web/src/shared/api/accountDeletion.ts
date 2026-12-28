import { apiClient } from './client'
import { unwrapData } from './unwrap'

export type AccountDeletionEligibility = {
  allowed: boolean
  blockers: string[]
  creditBalance: number
  creditForfeitRequired: boolean
  role: string
  passwordRequired?: boolean
}

export const accountDeletionApi = {
  eligibility: async (): Promise<AccountDeletionEligibility> =>
    unwrapData((await apiClient.get<unknown>('/me/account-deletion/eligibility')).data),
  delete: async (body: {
    currentPassword?: string
    agreeCreditForfeit: boolean
    confirmPhrase: string
    socialProvider?: 'GOOGLE' | 'APPLE' | 'FACEBOOK'
    socialIdToken?: string
    socialNonce?: string
  }): Promise<void> => {
    await apiClient.post('/me/account-deletion', body)
  },
}