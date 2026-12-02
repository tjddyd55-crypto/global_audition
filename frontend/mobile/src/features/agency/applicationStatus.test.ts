import {
  agencyStateHintKey,
  agencyStateKey,
  documentUploadPart,
  isOpenAgencyApplication,
  needsAgencyStatusScreen,
  needsRoleRefresh,
} from './applicationStatus'

describe('agency application status', () => {
  it('routes pending agency signups to the status screen, not approved agencies or applicants', () => {
    expect(needsAgencyStatusScreen({ role: 'APPLICANT', signupIntent: 'AGENCY', agencyApplicationState: 'PENDING' })).toBe(true)
    expect(needsAgencyStatusScreen({ role: 'APPLICANT', signupIntent: 'AGENCY', agencyApplicationState: 'REJECTED' })).toBe(true)
    expect(needsAgencyStatusScreen({ role: 'AGENCY', signupIntent: 'AGENCY', agencyApplicationState: 'APPROVED' })).toBe(false)
    expect(needsAgencyStatusScreen({ role: 'APPLICANT', signupIntent: null, agencyApplicationState: null })).toBe(false)
    expect(needsAgencyStatusScreen(null)).toBe(false)
  })

  it('asks for a fresh session when approval and role disagree', () => {
    expect(needsRoleRefresh({ role: 'APPLICANT', agencyApplicationState: 'PENDING' }, 'APPROVED')).toBe(true)
    expect(needsRoleRefresh({ role: 'AGENCY', agencyApplicationState: 'APPROVED' })).toBe(false)
    expect(needsRoleRefresh({ role: 'AGENCY', agencyApplicationState: 'APPROVED' }, 'SUSPENDED')).toBe(true)
    expect(needsRoleRefresh({ role: 'APPLICANT', agencyApplicationState: 'PENDING' })).toBe(false)
  })

  it('maps states to catalog keys and open states', () => {
    expect(agencyStateKey('COUNTRY_REVIEW')).toBe('agencyApplication.stateCOUNTRY_REVIEW')
    expect(agencyStateKey('weird')).toBe('agencyApplication.statePENDING')
    expect(agencyStateHintKey('SUSPENDED')).toBe('agencyApplication.suspendedHint')
    expect(isOpenAgencyApplication('HQ_REVIEW')).toBe(true)
    expect(isOpenAgencyApplication('APPROVED')).toBe(false)
  })

  it('builds an upload part with a safe image type', () => {
    expect(documentUploadPart({ uri: 'file:///a', mimeType: 'image/png' })).toEqual({ uri: 'file:///a', name: 'business-registration.png', type: 'image/png' })
    expect(documentUploadPart({ uri: 'file:///b', mimeType: 'video/mp4', fileName: 'x.mp4' }).type).toBe('image/jpeg')
  })
})
