const LOGIN_PATH = '/auth/login'

type ApiFailure = {
  name: 'ApiError'
  status: number
}

/** 로그인 실패를 계정 값 없이 구분한다. 401만 잘못된 계정으로 본다. */
export function loginFailureMessageKey(error: unknown): string {
  if (isApiFailure(error) && error.status === 401) return 'auth.loginError'
  if (isApiFailure(error) && error.status === 0) return 'auth.serverUnreachable'
  if (isApiFailure(error)) return 'auth.requestFailed'
  if (error instanceof Error && error.message === 'invalid login response') return 'auth.loginInvalidResponse'
  if (isSecureStoreFailure(error)) return 'auth.tokenSaveFailed'
  return 'auth.requestFailed'
}

/** CI 진단용. 호스트와 오류 종류만 남기고 이메일·비밀번호·토큰은 넣지 않는다. */
export function describeLoginFailure(error: unknown, apiBaseUrl: string): string {
  const host = apiHost(apiBaseUrl)
  if (isApiFailure(error)) {
    return `kind=api status=${error.status} host=${host} path=${LOGIN_PATH}`
  }
  const name = error instanceof Error && error.name ? error.name : 'unknown'
  return `kind=other name=${safeToken(name)} reason=${loginFailureReason(error)} host=${host} path=${LOGIN_PATH}`
}

function loginFailureReason(error: unknown): string {
  if (error instanceof Error && error.message === 'invalid login response') return 'invalid_response'
  if (isSecureStoreFailure(error)) return 'secure_store'
  return 'unclassified'
}

function isSecureStoreFailure(error: unknown): boolean {
  if (!(error instanceof Error)) return false
  const message = error.message.toLowerCase()
  return message.includes('securestore')
    || message.includes('keychain')
    || message.includes('entitlement')
    || message.includes('-34018')
    || message.includes('setvaluewithkeyasync')
}

export function apiHost(apiBaseUrl: string): string {
  try {
    return new URL(apiBaseUrl).host || 'unknown'
  } catch {
    return 'unknown'
  }
}

function safeToken(value: string): string {
  return /^[A-Za-z][A-Za-z0-9]*$/.test(value) ? value : 'unknown'
}

function isApiFailure(error: unknown): error is ApiFailure {
  if (!error || typeof error !== 'object') return false
  const candidate = error as { name?: unknown; status?: unknown }
  return candidate.name === 'ApiError' && typeof candidate.status === 'number'
}

export function iapReviewDiagnosticsEnabled(): boolean {
  return process.env.EXPO_PUBLIC_IAP_REVIEW_DIAGNOSTICS === '1'
}
