import { headers } from 'next/headers'

const PREVIEW_HOST = 'frontend-develop-3d3e.up.railway.app'
const DEFAULT_BUNDLE = 'com.globalaudition.app'

/**
 * iOS Universal Links apple-app-site-association
 *
 * Set `APPLE_APP_LINK_TEAM_ID` (Apple Developer Team ID).
 * Optional `IOS_APP_LINK_HOSTS` (comma-separated) limits which Host headers return this document.
 * Optional `IOS_APP_BUNDLE_ID` overrides bundle id (default com.globalaudition.app).
 */
export function GET(request: Request) {
  const requestHeaders = headers()
  const host =
    requestHeaders.get('x-forwarded-host') ?? requestHeaders.get('host') ?? new URL(request.url).host
  const hostLower = host.toLowerCase()

  const teamId = process.env.APPLE_APP_LINK_TEAM_ID?.trim()
  const bundleId = process.env.IOS_APP_BUNDLE_ID?.trim() || DEFAULT_BUNDLE
  const allowedHosts = parseCsv(process.env.IOS_APP_LINK_HOSTS)

  if (!teamId) {
    return new Response('Not Found', { status: 404 })
  }

  if (allowedHosts.length > 0) {
    if (!allowedHosts.includes(hostLower)) {
      return new Response('Not Found', { status: 404 })
    }
  } else if (hostLower !== PREVIEW_HOST) {
    return new Response('Not Found', { status: 404 })
  }

  const appId = `${teamId}.${bundleId}`
  const locales = ['ko', 'en', 'mn', 'km', 'uz', 'zh-cn', 'zh-tw', 'ja']
  const components = locales.flatMap((locale) => [
    { '/': `/${locale}/auditions/*`, comment: 'Audition detail' },
    { '/': `/${locale}/auditions/*/vote`, comment: 'Audition vote' },
    { '/': `/${locale}/channel/*`, comment: 'Channel profile' },
  ])

  return Response.json(
    {
      applinks: {
        apps: [],
        details: [
          {
            appID: appId,
            components,
          },
        ],
      },
    },
    {
      headers: {
        'Content-Type': 'application/json',
        'Cache-Control': 'public, max-age=300',
      },
    },
  )
}

function parseCsv(raw: string | undefined): string[] {
  if (!raw?.trim()) return []
  return raw
    .split(',')
    .map((part) => part.trim().toLowerCase())
    .filter(Boolean)
}