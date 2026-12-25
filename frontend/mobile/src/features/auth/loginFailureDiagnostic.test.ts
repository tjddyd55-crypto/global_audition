import { describeLoginFailure, loginFailureMessageKey } from './loginFailureDiagnostic'

function apiError(status: number, message: string) {
  return Object.assign(new Error(message), { name: 'ApiError', status })
}

describe('loginFailureMessageKey', () => {
  it('keeps credential rejection separate from network and session failures', () => {
    expect(loginFailureMessageKey(apiError(401, 'Invalid email or password'))).toBe('auth.loginError')
    expect(loginFailureMessageKey(apiError(0, 'timeout'))).toBe('auth.serverUnreachable')
    expect(loginFailureMessageKey(apiError(500, 'server'))).toBe('auth.requestFailed')
    expect(loginFailureMessageKey(new TypeError('Network request failed'))).toBe('auth.requestFailed')
    expect(loginFailureMessageKey(new Error('invalid login response'))).toBe('auth.loginInvalidResponse')
    expect(loginFailureMessageKey(new Error("Calling the 'setValueWithKeyAsync' function has failed"))).toBe('auth.tokenSaveFailed')
  })
})

describe('describeLoginFailure', () => {
  it('records status and host without credential values', () => {
    const detail = describeLoginFailure(
      apiError(401, 'Invalid email or password'),
      'https://frontend-production-8613a.up.railway.app/api',
    )
    expect(detail).toBe('kind=api status=401 host=frontend-production-8613a.up.railway.app path=/auth/login')
    expect(detail).not.toContain('Invalid email or password')
  })

  it('records a non-api error class without the error message', () => {
    const detail = describeLoginFailure(
      new TypeError('password=secret'),
      'https://frontend-production-8613a.up.railway.app/api',
    )
    expect(detail).toBe('kind=other name=TypeError reason=unclassified host=frontend-production-8613a.up.railway.app path=/auth/login')
    expect(detail).not.toContain('secret')
  })
})
