import { readFileSync } from 'fs'
import { join } from 'path'
import { facebookSignInConfigured, readFacebookAppId } from './facebookAppId'

describe('Facebook app ID gating', () => {
  const original = process.env.EXPO_PUBLIC_FACEBOOK_APP_ID

  afterEach(() => {
    if (original === undefined) delete process.env.EXPO_PUBLIC_FACEBOOK_APP_ID
    else process.env.EXPO_PUBLIC_FACEBOOK_APP_ID = original
  })

  it('reads the Expo public app ID through a static process.env property', () => {
    const source = readFileSync(join(__dirname, 'facebookAppId.ts'), 'utf8')
    const code = source.replace(/\/\*[\s\S]*?\*\//g, '').replace(/\/\/.*$/gm, '')
    expect(code).toContain('process.env.EXPO_PUBLIC_FACEBOOK_APP_ID')
    expect(code).not.toMatch(/=\s*process\.env\b/)
    expect(code).not.toMatch(/(?<!process\.)env\.EXPO_PUBLIC_FACEBOOK_APP_ID/)
    expect(code).not.toMatch(/env\s*=\s*process\.env/)
  })

  it('hides Facebook when the public app ID is unset', () => {
    delete process.env.EXPO_PUBLIC_FACEBOOK_APP_ID
    expect(readFacebookAppId()).toBe('')
    expect(facebookSignInConfigured()).toBe(false)
    expect(facebookSignInConfigured('  ')).toBe(false)
    expect(readFacebookAppId('')).toBe('')
  })

  it('treats a trimmed app ID as configured', () => {
    expect(readFacebookAppId(' 12345 ')).toBe('12345')
    expect(facebookSignInConfigured('12345')).toBe(true)
    process.env.EXPO_PUBLIC_FACEBOOK_APP_ID = ' 67890 '
    expect(readFacebookAppId()).toBe('67890')
    expect(facebookSignInConfigured()).toBe(true)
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

  it('consumes each Facebook and Google auth response only once', () => {
    const buttons = readFileSync(join(__dirname, 'SocialLoginButtons.tsx'), 'utf8')
    expect(buttons).toContain("from './consumeAuthResponse'")
    expect(buttons.match(/takeFreshAuthResponse\(/g)?.length).toBe(4)
    expect(buttons).toContain('function FacebookSignInButton')
    expect(buttons).toContain('function GoogleSignInButton')
    expect(buttons).toContain('export function FacebookDeletionReauth')
    expect(buttons).toContain('export function GoogleDeletionReauth')
  })
})
