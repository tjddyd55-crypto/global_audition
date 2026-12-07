import { buildWebSessionBootstrap, webOrigin } from './webSessionBootstrap'

type Store = Record<string, string>

function run(script: string, origin: string, initial: Store = {}): Store {
  const store: Store = { ...initial }
  const localStorage = {
    setItem: (k: string, v: string) => { store[k] = v },
    removeItem: (k: string) => { delete store[k] },
  }
  const window = { location: { origin }, localStorage }
  new Function('window', script)(window)
  return store
}

const WEB = 'https://frontend-production-8613a.up.railway.app'

describe('buildWebSessionBootstrap', () => {
  it('writes the app session into the web storage keys on our origin', () => {
    const store = run(buildWebSessionBootstrap({ token: 'jwt.a.b', role: 'AGENCY', userId: 'u1' }, `${WEB}/`), WEB)
    expect(store).toEqual({ token: 'jwt.a.b', accessToken: 'jwt.a.b', auth_token: 'jwt.a.b', userRole: 'AGENCY', userId: 'u1' })
  })

  it('does nothing on another origin', () => {
    const store = run(buildWebSessionBootstrap({ token: 't', role: 'AGENCY', userId: 'u1' }, WEB), 'https://evil.example', { keep: '1' })
    expect(store).toEqual({ keep: '1' })
  })

  it('clears a stale web session when the app is logged out', () => {
    const store = run(buildWebSessionBootstrap(null, WEB), WEB, { token: 'old', accessToken: 'old', auth_token: 'old', userRole: 'APPLICANT', userId: 'x', other: 'y' })
    expect(store).toEqual({ other: 'y' })
  })

  it('escapes token content safely', () => {
    const token = `a"';</script>b`
    const store = run(buildWebSessionBootstrap({ token, role: 'AGENCY', userId: 'u' }, WEB), WEB)
    expect(store.token).toBe(token)
  })

  it('returns a no-op for an invalid web url', () => {
    expect(buildWebSessionBootstrap(null, 'not a url')).toBe('true;')
    expect(webOrigin('not a url')).toBeNull()
  })
})
