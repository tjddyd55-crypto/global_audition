import { headers } from 'next/headers'

const PACKAGE_NAME = 'com.globalaudition.app'

/**
 * Android App Links assetlinks.json
 *
 * SHA-256 지문은 `ANDROID_APP_LINK_SHA256_FINGERPRINTS` 또는
 * preview 전용 `ANDROID_PREVIEW_APP_LINK_SHA256` 로만 받는다.
 * 저장소에 가짜 지문을 하드코딩하지 않는다.
 */
export function GET(request: Request) {
  const requestHeaders = headers()
  const host =
    requestHeaders.get('x-forwarded-host') ?? requestHeaders.get('host') ?? new URL(request.url).host
  const hostLower = host.toLowerCase()

  const allowedHosts = parseCsv(process.env.ANDROID_APP_LINK_HOSTS)
  if (allowedHosts.length > 0 && !allowedHosts.includes(hostLower)) {
    return Response.json([], { status: 404 })
  }

  const fingerprints = uniqueFingerprints([
    ...parseCsv(process.env.ANDROID_APP_LINK_SHA256_FINGERPRINTS),
    ...parseCsv(process.env.ANDROID_PREVIEW_APP_LINK_SHA256),
  ])

  if (fingerprints.length === 0) {
    return Response.json([], { status: 404 })
  }

  return Response.json(
    [
      {
        relation: ['delegate_permission/common.handle_all_urls'],
        target: {
          namespace: 'android_app',
          package_name: PACKAGE_NAME,
          sha256_cert_fingerprints: fingerprints,
        },
      },
    ],
    { headers: { 'Cache-Control': 'public, max-age=300' } },
  )
}

function parseCsv(raw: string | undefined): string[] {
  if (!raw?.trim()) return []
  return raw
    .split(',')
    .map((part) => part.trim())
    .filter(Boolean)
}

function uniqueFingerprints(values: string[]): string[] {
  return [...new Set(values)]
}
