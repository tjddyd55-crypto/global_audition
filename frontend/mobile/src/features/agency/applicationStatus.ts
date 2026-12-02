import type { AuthMe } from '../../api/types'

export const AGENCY_APPLICATION_ROUTE = '/agency/application'

const OPEN = new Set(['PENDING', 'COUNTRY_REVIEW', 'HQ_REVIEW'])
const AGENCY_ROLES = new Set(['AGENCY', 'AGENCY_ADMIN'])
const STATE_KEYS = new Set(['PENDING', 'COUNTRY_REVIEW', 'HQ_REVIEW', 'APPROVED', 'REJECTED', 'SUSPENDED'])

export function isOpenAgencyApplication(state: string | null | undefined): boolean {
  return Boolean(state && OPEN.has(state))
}

/** 기획사로 가입했지만 아직 기획사 권한이 없는 계정. 로그인·가입 직후 신청 상태 화면으로 보낸다. */
export function needsAgencyStatusScreen(me: Pick<AuthMe, 'role' | 'signupIntent' | 'agencyApplicationState'> | null | undefined): boolean {
  if (!me || AGENCY_ROLES.has(me.role)) return false
  if (!me.agencyApplicationState) return false
  return me.signupIntent === 'AGENCY' || isOpenAgencyApplication(me.agencyApplicationState)
}

/** 승인 상태인데 세션 역할이 아직 기획사가 아니면 토큰을 다시 받아야 한다. */
export function needsRoleRefresh(me: Pick<AuthMe, 'role' | 'agencyApplicationState'> | null | undefined, approvalState?: string | null): boolean {
  if (!me) return false
  const state = approvalState ?? me.agencyApplicationState
  if (state === 'APPROVED') return !AGENCY_ROLES.has(me.role)
  if (state === 'REJECTED' || state === 'SUSPENDED') return me.role === 'AGENCY'
  return false
}

export function agencyStateKey(state: string | null | undefined): string {
  return `agencyApplication.state${state && STATE_KEYS.has(state) ? state : 'PENDING'}`
}

export function agencyStateHintKey(state: string | null | undefined): string {
  if (state === 'APPROVED') return 'agencyApplication.approvedHint'
  if (state === 'REJECTED') return 'agencyApplication.rejectedHint'
  if (state === 'SUSPENDED') return 'agencyApplication.suspendedHint'
  return 'agencyApplication.pendingHint'
}

/** 사진 선택기 결과를 업로드 파트로. 서버가 바이트를 다시 검사하므로 여기서는 이름·형식만 맞춘다. */
export function documentUploadPart(picked: { uri: string; mimeType?: string; fileName?: string }): { uri: string; name: string; type: string } {
  const type = picked.mimeType && /^image\/(jpeg|png|webp)$/.test(picked.mimeType) ? picked.mimeType : 'image/jpeg'
  const ext = type === 'image/png' ? 'png' : type === 'image/webp' ? 'webp' : 'jpg'
  return { uri: picked.uri, name: picked.fileName || `business-registration.${ext}`, type }
}
