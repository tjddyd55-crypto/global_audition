import { execSync } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'

import packageJson from '../../package.json'

const assetsDir = path.join(__dirname, '../../assets')

function readPngSize(file: string): { width: number; height: number; hasAlpha: boolean } {
  const buf = fs.readFileSync(file)
  const width = buf.readUInt32BE(16)
  const height = buf.readUInt32BE(20)
  const colorType = buf[25]
  const hasAlpha = colorType === 4 || colorType === 6
  return { width, height, hasAlpha }
}

describe('brand icon assets', () => {
  it('ships required mobile PNG sizes and transparency rules', () => {
    const icon = readPngSize(path.join(assetsDir, 'icon.png'))
    expect(icon).toMatchObject({ width: 1024, height: 1024, hasAlpha: false })

    const adaptive = readPngSize(path.join(assetsDir, 'adaptive-icon.png'))
    expect(adaptive).toMatchObject({ width: 1024, height: 1024, hasAlpha: true })

    const splash = readPngSize(path.join(assetsDir, 'splash-icon.png'))
    expect(splash).toMatchObject({ width: 1024, height: 1024, hasAlpha: true })

    const favicon = readPngSize(path.join(assetsDir, 'favicon.png'))
    expect(favicon).toMatchObject({ width: 48, height: 48, hasAlpha: false })
  })

  it('uses GLOBAL AUDITION as the sole app display name (no per-locale overrides)', () => {
    const out = execSync('npx expo config --type public --json', {
      cwd: path.join(__dirname, '../..'),
      encoding: 'utf8',
      env: { ...process.env, CI: '1' },
    })
    const config = JSON.parse(out) as {
      name: string
      splash: { backgroundColor: string }
      android: { adaptiveIcon: { backgroundColor: string } }
      ios: { infoPlist: { CFBundleAllowMixedLocalizations: boolean } }
      locales?: Record<string, string>
    }
    expect(config.name).toBe('GLOBAL AUDITION')
    expect(config.locales).toBeUndefined()
    expect(config.splash.backgroundColor).toBe('#2A1B6E')
    expect(config.android.adaptiveIcon.backgroundColor).toBe('#2A1B6E')
    expect(config.ios.infoPlist.CFBundleAllowMixedLocalizations).toBe(true)
    expect(packageJson.private).toBe(true)
  })
})