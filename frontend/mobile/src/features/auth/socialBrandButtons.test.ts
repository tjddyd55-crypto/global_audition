import { readFileSync } from 'fs'
import { join } from 'path'

function readAuthFile(name: string): string {
  return readFileSync(join(__dirname, name), 'utf8')
}

describe('social brand buttons', () => {
  it('draws official Google, Apple, and Facebook vector marks with react-native-svg', () => {
    const icons = readAuthFile('SocialBrandIcons.tsx')
    expect(icons).toContain("from 'react-native-svg'")
    expect(icons).toContain('#EA4335')
    expect(icons).toContain('#4285F4')
    expect(icons).toContain('#FBBC05')
    expect(icons).toContain('#34A853')
    expect(icons).toContain('export function GoogleGIcon')
    expect(icons).toContain('export function AppleLogoIcon')
    expect(icons).toContain('export function FacebookFIcon')
    expect(icons).toContain('fill="#FFFFFF"')
  })

  it('uses official brand colors on the shared social button', () => {
    const button = readAuthFile('SocialBrandButton.tsx')
    expect(button).toContain("background: '#FFFFFF'")
    expect(button).toContain("text: '#1F1F1F'")
    expect(button).toContain("border: '#DADCE0'")
    expect(button).toContain("pressed: '#F8F9FA'")
    expect(button).toContain("background: '#000000'")
    expect(button).toContain("pressed: '#1A1A1A'")
    expect(button).toContain("background: '#1877F2'")
    expect(button).toContain("pressed: '#166FE5'")
  })

  it('renders branded buttons on login and account deletion reauth', () => {
    const buttons = readAuthFile('SocialLoginButtons.tsx')
    const deletion = readFileSync(join(__dirname, '../../../app/account-deletion.tsx'), 'utf8')
    expect(buttons).toContain('provider="GOOGLE"')
    expect(buttons).toContain('provider="APPLE"')
    expect(buttons).toContain('provider="FACEBOOK"')
    expect(buttons).not.toContain("from '../../ui/Button'")
    expect(deletion).toContain('SocialBrandButton')
    expect(deletion).toContain('provider="APPLE"')
  })
})
