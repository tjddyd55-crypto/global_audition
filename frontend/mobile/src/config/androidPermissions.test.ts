const BLOCKED_MEDIA_PERMISSIONS = [
  'android.permission.READ_MEDIA_IMAGES',
  'android.permission.READ_MEDIA_VIDEO',
  'android.permission.READ_EXTERNAL_STORAGE',
  'android.permission.WRITE_EXTERNAL_STORAGE',
  'android.permission.CAMERA',
  'android.permission.RECORD_AUDIO',
] as const

describe('android media permissions', () => {
  it('blocks broad photo/video/storage and camera/mic permissions; the app only uses the Photo Picker', () => {
    const cfg = require('../../app.config').default({ config: {} }) as {
      android?: { permissions?: string[]; blockedPermissions?: string[] }
      ios?: { infoPlist?: Record<string, unknown> }
      plugins?: unknown[]
    }
    const granted = cfg.android?.permissions ?? []
    const blocked = cfg.android?.blockedPermissions ?? []
    for (const permission of BLOCKED_MEDIA_PERMISSIONS) {
      expect(granted).not.toContain(permission)
      expect(blocked).toContain(permission)
    }
    expect(granted).toEqual(expect.arrayContaining([
      'android.permission.INTERNET',
      'android.permission.ACCESS_NETWORK_STATE',
    ]))
    expect(cfg.ios?.infoPlist?.NSCameraUsageDescription).toBeUndefined()
    expect(cfg.ios?.infoPlist?.NSMicrophoneUsageDescription).toBeUndefined()

    const picker = (cfg.plugins ?? []).find(
      (plugin) => Array.isArray(plugin) && plugin[0] === 'expo-image-picker',
    ) as [string, { cameraPermission?: unknown; microphonePermission?: unknown }] | undefined
    expect(picker?.[1]).toMatchObject({ cameraPermission: false, microphonePermission: false })
  })
})
