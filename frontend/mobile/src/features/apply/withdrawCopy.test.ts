import { refundAmountLabel, withdrawConfirmMessage, withdrawResultMessage, withdrawalPolicyNotice, type WithdrawalPreview } from './withdrawCopy'

const t = (key: string, v?: Record<string, string>) => `${key}${v ? JSON.stringify(v) : ''}`
const base: WithdrawalPreview = { applicationId: 'a', status: 'SUBMITTED', alreadyWithdrawn: false, refundEligible: true, rail: 'POINT', points: 3000, paidCredits: 0, freeCredits: 0, deadlineAt: null, deadlineDate: '2027-01-20', auditionZone: 'Asia/Seoul' }

describe('withdrawCopy', () => {
  it('formats refund amount with commas per rail', () => {
    expect(refundAmountLabel(base)).toBe('3,000 P')
    expect(refundAmountLabel({ rail: 'CREDIT', points: 0, paidCredits: 2, freeCredits: 1 })).toBe('3 C')
  })
  it('says clearly whether a refund applies', () => {
    expect(withdrawConfirmMessage(base, t)).toContain('withdraw.confirmRefund')
    expect(withdrawConfirmMessage(base, t)).toContain('3,000 P')
    expect(withdrawConfirmMessage({ ...base, refundEligible: false }, t)).toContain('withdraw.confirmNoRefund')
    expect(withdrawResultMessage({ applicationId: 'a', status: 'WITHDRAWN', refunded: false, rail: 'NONE', points: 0, paidCredits: 0, freeCredits: 0, withdrawnAt: '' }, t)).toBe('withdraw.doneNoRefund')
  })
})

describe('withdrawalPolicyNotice', () => {
  const t = (k: string, v?: Record<string, string>) => `${k}${v ? JSON.stringify(v) : ''}`
  it('uses the server deadline date', () => {
    expect(withdrawalPolicyNotice({ auditionId: 'a', deadlineDate: '2027-01-20', auditionZone: 'Asia/Seoul', refundUntilDeadline: true }, t)).toBe('withdraw.policyNotice{"deadline":"2027-01-20"}')
  })
  it('falls back without a deadline and hides when the rule is off', () => {
    expect(withdrawalPolicyNotice({ auditionId: 'a', deadlineDate: null, auditionZone: 'UTC', refundUntilDeadline: true }, t)).toBe('withdraw.policyNoticeNoDeadline')
    expect(withdrawalPolicyNotice({ auditionId: 'a', deadlineDate: '2027-01-20', auditionZone: 'UTC', refundUntilDeadline: false }, t)).toBeNull()
  })
})
