import { readFileSync } from 'fs'
import { join } from 'path'

function readAuthFile(name: string): string {
  return readFileSync(join(__dirname, name), 'utf8')
}

function readPngSize(file: string): { width: number; height: number; hasAlpha: boolean } {
  const buf = readFileSync(file)
  return {
    width: buf.readUInt32BE(16),
    height: buf.readUInt32BE(20),
    hasAlpha: buf[25] === 4 || buf[25] === 6,
  }
}

describe('social brand buttons', () => {
  it('ships official Google, Apple, and Facebook PNG marks without a native SVG module', () => {
    const icons = readAuthFile('SocialBrandIcons.tsx')
    const pkg = readFileSync(join(__dirname, '../../../package.json'), 'utf8')
    expect(pkg).not.toContain('react-native-svg')
    expect(icons).not.toContain('react-native-svg')
    expect(icons).toContain("from 'react-native'")
    expect(icons).toContain('<Image')
    expect(icons).toContain('assets/brand/google-g.png')
    expect(icons).toContain('assets/brand/apple-logo.png')
    expect(icons).toContain('assets/brand/facebook-f.png')
    expect(icons).toContain('accessibilityElementsHidden')
    expect(icons).toContain('importantForAccessibility="no"')
  })

  it('bundles 1x/2x/3x transparent brand mark PNGs at 20/40/60px', () => {
    const brandDir = join(__dirname, '../../../assets/brand')
    const marks = ['google-g', 'apple-logo', 'facebook-f']
    for (const mark of marks) {
      expect(readPngSize(join(brandDir, `${mark}.png`))).toEqual({ width: 20, height: 20, hasAlpha: true })
      expect(readPngSize(join(brandDir, `${mark}@2x.png`))).toEqual({ width: 40, height: 40, hasAlpha: true })
      expect(readPngSize(join(brandDir, `${mark}@3x.png`))).toEqual({ width: 60, height: 60, hasAlpha: true })
    }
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
