/**
 * @jest-environment node
 */

jest.mock('next/headers', () => ({
  headers: () => new Headers(),
}))

const PROD_HOST = 'frontend-production-8613a.up.railway.app'
const PLAY_SIGNING =
  '6D:27:59:16:FA:06:48:3D:3A:DE:BF:C0:4A:AC:7F:34:BB:DA:B2:43:58:DE:E5:89:97:05:AB:94:D0:2B:4C:A5'
const UPLOAD_KEY =
  '2C:A9:07:F4:18:98:DE:B7:CF:FC:00:5F:58:4A:C3:29:B4:5F:DF:BB:26:4B:CA:52:16:A8:2E:C5:1C:70:21:3E'
const PROD_URL = `https://${PROD_HOST}/.well-known/assetlinks.json`

describe('assetlinks.json route', () => {
  const originalFingerprints = process.env.ANDROID_APP_LINK_SHA256_FINGERPRINTS
  const originalHosts = process.env.ANDROID_APP_LINK_HOSTS
  const originalPreview = process.env.ANDROID_PREVIEW_APP_LINK_SHA256

  const restore = (key: string, value: string | undefined) => {
    if (value === undefined) delete process.env[key]
    else process.env[key] = value
  }

  afterEach(() => {
    restore('ANDROID_APP_LINK_SHA256_FINGERPRINTS', originalFingerprints)
    restore('ANDROID_APP_LINK_HOSTS', originalHosts)
    restore('ANDROID_PREVIEW_APP_LINK_SHA256', originalPreview)
    jest.resetModules()
  })

  it('returns 404 when fingerprints are unset', async () => {
    delete process.env.ANDROID_APP_LINK_SHA256_FINGERPRINTS
    delete process.env.ANDROID_PREVIEW_APP_LINK_SHA256
    delete process.env.ANDROID_APP_LINK_HOSTS
    jest.resetModules()
    const { GET } = await import('../route')
    const res = await GET(new Request(PROD_URL))
    expect(res.status).toBe(404)
  })

  it('serves both Play App Signing and upload-key fingerprints for com.globalaudition.app', async () => {
    process.env.ANDROID_APP_LINK_HOSTS = PROD_HOST
    process.env.ANDROID_APP_LINK_SHA256_FINGERPRINTS = `${PLAY_SIGNING},${UPLOAD_KEY}`
    jest.resetModules()
    const { GET } = await import('../route')
    const res = await GET(new Request(PROD_URL))
    expect(res.status).toBe(200)
    expect(res.headers.get('content-type')).toMatch(/application\/json/)
    const body = await res.json()
    expect(body).toEqual([
      {
        relation: ['delegate_permission/common.handle_all_urls'],
        target: {
          namespace: 'android_app',
          package_name: 'com.globalaudition.app',
          sha256_cert_fingerprints: [PLAY_SIGNING, UPLOAD_KEY],
        },
      },
    ])
  })

  it('returns 404 when the Host is not in ANDROID_APP_LINK_HOSTS', async () => {
    process.env.ANDROID_APP_LINK_HOSTS = PROD_HOST
    process.env.ANDROID_APP_LINK_SHA256_FINGERPRINTS = `${PLAY_SIGNING},${UPLOAD_KEY}`
    jest.resetModules()
    const { GET } = await import('../route')
    const res = await GET(new Request('https://evil.example.com/.well-known/assetlinks.json'))
    expect(res.status).toBe(404)
  })
})
