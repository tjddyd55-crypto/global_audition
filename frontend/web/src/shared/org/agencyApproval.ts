/**
 * 기획사 승인 상태·결정 한국어 표기(관리자 화면 전용, i18n 없음).
 * 서버 SSOT: backend AgencyApproval. 국가 관리자가 기본 최종 승인, 본사는 어느 단계든 덮어쓴다.
 */
export const OPEN_APPROVAL_STATES = ['PENDING', 'COUNTRY_REVIEW', 'HQ_REVIEW'] as const

const STATE_KO: Record<string, string> = {
  PENDING: '신청 대기',
  COUNTRY_REVIEW: '국가 검토 중',
  HQ_REVIEW: '본사 검토 요청',
  APPROVED: '승인',
  REJECTED: '반려',
  SUSPENDED: '정지',
}

const ACTION_KO: Record<string, string> = {
  REGISTER: '신청 접수',
  SUBMIT: '국가 접수',
  SUPPLEMENT: '보완 요청',
  RECOMMEND: '본사 검토 요청',
  COUNTRY_APPROVE: '국가 관리자 승인',
  COUNTRY_REJECT: '국가 관리자 반려',
  HQ_APPROVE: '본사 승인',
  HQ_REJECT: '본사 반려',
  SUSPEND: '본사 정지',
}

const ROLE_KO: Record<string, string> = {
  SUPER_ADMIN: '본사',
  GLOBAL_SUPER_ADMIN: '본사',
  COUNTRY_ADMIN: '국가 관리자',
  COUNTRY_STAFF: '국가 직원',
}

export function approvalStateKo(state: string | null | undefined): string {
  if (!state) return '—'
  return STATE_KO[state] ?? state
}

export function approvalActionKo(action: string | null | undefined): string {
  if (!action) return '—'
  return ACTION_KO[action] ?? action
}

export function approvalActorRoleKo(role: string | null | undefined): string {
  if (!role) return '신청자'
  return ROLE_KO[role] ?? '신청자'
}

export function isOpenApprovalState(state: string | null | undefined): boolean {
  return Boolean(state) && (OPEN_APPROVAL_STATES as readonly string[]).includes(state as string)
}

/** 서버 오류 코드 → 관리자용 한국어. */
export function approvalErrorKo(code: string | null | undefined): string | null {
  switch (code) {
    case 'APPROVAL_TRANSITION_DENIED':
      return '현재 상태에서는 이 결정을 할 수 없습니다.'
    case 'COUNTRY_ADMIN_APPROVAL_REQUIRED':
      return '최종 승인은 국가 관리자만 할 수 있습니다.'
    case 'COUNTRY_SCOPE_DENIED':
      return '담당 국가의 신청만 처리할 수 있습니다.'
    case 'HQ_APPROVAL_REQUIRED':
    case 'HQ_ONLY':
      return '본사만 할 수 있는 작업입니다.'
    case 'USER_NOT_FOUND':
      return '해당 이메일로 가입한 활성 계정이 없습니다.'
    case 'DOCUMENT_NOT_FOUND':
      return '제출된 사업자 서류가 없습니다.'
    case 'STORAGE_UNAVAILABLE':
      return '서류 저장소를 사용할 수 없습니다.'
    default:
      return null
  }
}
