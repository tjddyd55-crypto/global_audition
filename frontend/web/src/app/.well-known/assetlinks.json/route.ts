import { headers } from 'next/headers'

const PREVIEW_HOST = 'frontend-develop-3d3e.up.railway.app'

/**
 * Android App Links assetlinks.json
 *
 * Production SHA-256: set `ANDROID_APP_LINK_SHA256_FINGERPRINTS` (comma-separated, colon hex).
 * Do not invent fingerprints — use Play App Signing + EAS upload key from Play Console.
 * Optional `ANDROID_APP_LINK_HOSTS` restricts which Host headers return this document (comma-separated).
 */
export function GET(request: Request) {
  const requestHeaders = headers()
  const host =
    requestHeaders.get('x-forwarded-host') ?? requestHeaders.get('host') ?? new URL(request.url).host
  const hostLower = host.toLowerCase()

  const allowedHosts = parseCsv(process.env.ANDROID_APP_LINK_HOSTS)
  const productionFingerprints = parseCsv(process.env.ANDROID_APP_LINK_SHA256_FINGERPRINTS)

  if (allowedHosts.length > 0) {
    if (!allowedHosts.includes(hostLower)) {
      return Response.json([], { status: 404 })
    }
  } else if (hostLower !== PREVIEW_HOST && productionFingerprints.length === 0) {
    return Response.json([], { status: 404 })
  }

  const fingerprints =
    hostLower === PREVIEW_HOST
      ? [
          // Dev/preview only — replace when Play internal testing keys are registered.
          process.env.ANDROID_PREVIEW_APP_LINK_SHA256?.trim() ??
            '2C:A9:07:F4:18:98:DE:B7:CF:FC:00:5F:58:4A:C3:29:B4:5F:DF:BB:26:4B:CA:52:16:A8:2E:C5:1C:70:21:3E',
        ]
      : productionFingerprints

  if (fingerprints.length === 0 || fingerprints.every((fp) => !fp)) {
    return Response.json([], { status: 404 })
  }

  return Response.json(
    [
      {
        relation: ['delegate_permission/common.handle_all_urls'],
        target: {
          namespace: 'android_app',
          package_name: 'com.globalaudition.app',
          sha256_cert_fingerprints: fingerprints.filter(Boolean),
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