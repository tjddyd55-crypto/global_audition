import { readFileSync } from 'fs'
import { join } from 'path'
import { googleClientIdForPlatform, googleSignInConfigured } from './googleClientIds'

const ids = {
  web: 'web-client',
  ios: '',
  android: '',
}

describe('Google client ID gating', () => {
  it('does not treat a web-only client ID as configured on iOS or Android', () => {
    expect(googleClientIdForPlatform('ios', ids)).toBe('')
    expect(googleClientIdForPlatform('android', ids)).toBe('')
    expect(googleSignInConfigured('ios', ids)).toBe(false)
    expect(googleSignInConfigured('android', ids)).toBe(false)
    expect(googleSignInConfigured('web', ids)).toBe(true)
  })

  it('requires the platform-specific client ID that Expo invariantClientId checks', () => {
    expect(googleSignInConfigured('ios', { web: '', ios: 'ios-client', android: '' })).toBe(true)
    expect(googleSignInConfigured('android', { web: '', ios: '', android: 'android-client' })).toBe(true)
    expect(googleSignInConfigured('ios', { web: 'web-client', ios: '', android: 'android-client' })).toBe(false)
  })
})

describe('Google auth hook mount guard', () => {
  it('keeps useIdTokenAuthRequest out of SocialLoginButtons and account deletion parents', () => {
    const buttons = readFileSync(join(__dirname, 'SocialLoginButtons.tsx'), 'utf8')
    const deletion = readFileSync(join(__dirname, '../../../app/account-deletion.tsx'), 'utf8')
    const parent = buttons.slice(
      buttons.indexOf('export function SocialLoginButtons'),
      buttons.indexOf('function GoogleSignInButton'),
    )
    expect(parent).not.toContain('useIdTokenAuthRequest')
    expect(buttons).toContain('googleReady ? <GoogleSignInButton')
    expect(deletion).not.toContain('useIdTokenAuthRequest')
    expect(deletion).toContain('googleSignInConfigured()')
    expect(deletion).toContain('<GoogleDeletionReauth')
    expect(parent).not.toContain('Facebook.useAuthRequest')
  })
})
