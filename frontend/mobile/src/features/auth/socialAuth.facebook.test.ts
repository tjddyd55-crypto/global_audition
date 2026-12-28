import { readFileSync } from 'fs'
import { join } from 'path'
import { facebookSignInConfigured, readFacebookAppId } from './facebookAppId'

describe('Facebook app ID gating', () => {
  it('hides Facebook when the public app ID is unset', () => {
    expect(readFacebookAppId({})).toBe('')
    expect(facebookSignInConfigured({})).toBe(false)
    expect(facebookSignInConfigured({ EXPO_PUBLIC_FACEBOOK_APP_ID: '  ' })).toBe(false)
  })

  it('treats a trimmed app ID as configured', () => {
    expect(readFacebookAppId({ EXPO_PUBLIC_FACEBOOK_APP_ID: ' 12345 ' })).toBe('12345')
    expect(facebookSignInConfigured({ EXPO_PUBLIC_FACEBOOK_APP_ID: '12345' })).toBe(true)
  })
})

describe('Facebook auth hook mount guard', () => {
  it('keeps Facebook.useAuthRequest out of SocialLoginButtons and account deletion parents', () => {
    const buttons = readFileSync(join(__dirname, 'SocialLoginButtons.tsx'), 'utf8')
    const deletion = readFileSync(join(__dirname, '../../../app/account-deletion.tsx'), 'utf8')
    const parent = buttons.slice(
      buttons.indexOf('export function SocialLoginButtons'),
      buttons.indexOf('function GoogleSignInButton'),
    )
    expect(parent).not.toContain('useAuthRequest')
    expect(buttons).toContain('facebookReady ? <FacebookSignInButton')
    expect(deletion).not.toContain('useAuthRequest')
    expect(deletion).toContain('facebookSignInConfigured()')
    expect(deletion).toContain('<FacebookDeletionReauth')
  })
})
