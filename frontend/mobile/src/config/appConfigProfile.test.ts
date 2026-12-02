import { PROFILE_WEB_URLS, resolveWebUrl } from '../../app.config'

describe('app.config profile web url', () => {
  it('preview profile without EXPO_PUBLIC_* uses the Development frontend (not Production)', () => {
    expect(resolveWebUrl({ EAS_BUILD_PROFILE: 'preview' })).toBe('https://frontend-develop-3d3e.up.railway.app')
  })

  it('explicit EXPO_PUBLIC_WEB_URL still wins', () => {
    expect(resolveWebUrl({ EAS_BUILD_PROFILE: 'preview', EXPO_PUBLIC_WEB_URL: 'http://10.0.2.2:3000' })).toBe('http://10.0.2.2:3000')
  })

  it('production / unknown profiles keep the existing default', () => {
    expect(resolveWebUrl({ EAS_BUILD_PROFILE: 'production' })).toBe('https://frontend-production-8613a.up.railway.app')
    expect(resolveWebUrl({})).toBe('https://frontend-production-8613a.up.railway.app')
  })

  it('preview default matches eas.json preview env', () => {
    const eas = require('../../eas.json') as { build: Record<string, { env?: Record<string, string> }> }
    expect(PROFILE_WEB_URLS.preview).toBe(eas.build.preview.env?.EXPO_PUBLIC_WEB_URL)
  })
})

describe('eas.json build env', () => {
  // EAS CLI rejects eas.json when any build env value is an empty string
  // ("... is not allowed to be empty"), which blocks every build and submit.
  it('has no empty env values in any build profile', () => {
    const eas = require('../../eas.json') as { build: Record<string, { env?: Record<string, string> }> }
    for (const [profile, cfg] of Object.entries(eas.build)) {
      for (const [key, value] of Object.entries(cfg.env ?? {})) {
        expect(`${profile}.${key}=${String(value).trim() === '' ? '<empty>' : 'ok'}`).toBe(`${profile}.${key}=ok`)
      }
    }
  })

  it('production App Links target the Prod host with autoVerify enabled', () => {
    const eas = require('../../eas.json') as { build: Record<string, { env?: Record<string, string> }> }
    const env = eas.build.production.env ?? {}
    expect(env.EXPO_PUBLIC_APP_LINK_HOST).toBe('frontend-production-8613a.up.railway.app')
    expect(env.EXPO_PUBLIC_APP_LINK_AUTO_VERIFY).toBe('true')
    expect(env.EXPO_PUBLIC_WEB_URL).toBe('https://frontend-production-8613a.up.railway.app')
  })
})
