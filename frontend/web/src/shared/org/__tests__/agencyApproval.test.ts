import {
  approvalActionKo,
  approvalActorRoleKo,
  approvalErrorKo,
  approvalStateKo,
  isOpenApprovalState,
} from '../agencyApproval'

describe('agency approval Korean labels', () => {
  it('labels states and decisions in Korean', () => {
    expect(approvalStateKo('PENDING')).toBe('신청 대기')
    expect(approvalStateKo('APPROVED')).toBe('승인')
    expect(approvalActionKo('COUNTRY_APPROVE')).toBe('국가 관리자 승인')
    expect(approvalActionKo('HQ_APPROVE')).toBe('본사 승인')
    expect(approvalActorRoleKo('COUNTRY_ADMIN')).toBe('국가 관리자')
    expect(approvalActorRoleKo(null)).toBe('신청자')
  })

  it('treats only undecided states as open', () => {
    expect(isOpenApprovalState('PENDING')).toBe(true)
    expect(isOpenApprovalState('HQ_REVIEW')).toBe(true)
    expect(isOpenApprovalState('APPROVED')).toBe(false)
    expect(isOpenApprovalState(undefined)).toBe(false)
  })

  it('maps server codes to Korean errors', () => {
    expect(approvalErrorKo('COUNTRY_ADMIN_APPROVAL_REQUIRED')).toContain('국가 관리자')
    expect(approvalErrorKo('UNKNOWN')).toBeNull()
  })
})
