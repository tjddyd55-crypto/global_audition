import { apiClient } from './client'

export type ReferralDashboard = {
  code: string
  ledger: string
  rewardsEnabled: boolean
  invitedCount: number
  rewardedCount: number
  history: Array<{ invited_user_id?: string; ledger?: string; amount?: number; milestone?: string; created_at?: string }>
}

export const referralsApi = {
  dashboard: async () => (await apiClient.get<ReferralDashboard>('/me/referrals')).data,
  issueCode: async () => (await apiClient.post<ReferralDashboard>('/me/referrals/code')).data,
}
