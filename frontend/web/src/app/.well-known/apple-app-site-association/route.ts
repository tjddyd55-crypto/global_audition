import { headers } from 'next/headers'

const DEFAULT_TEAM_ID = 'HVK2UWPBY9'
const DEFAULT_BUNDLE = 'com.globalaudition.app'
const LOCALES = ['ko', 'en', 'mn', 'km', 'uz', 'zh-cn', 'zh-tw', 'ja', 'zh']

/**
 * iOS Universal Links apple-app-site-association
 *
 * `APPLE_APP_LINK_TEAM_ID` 가 없으면 Team ID `HVK2UWPBY9` 를 쓴다.
 * `IOS_APP_BUNDLE_ID` 기본값은 `com.globalaudition.app`.
 * `IOS_APP_LINK_HOSTS` 가 있으면 해당 Host 에서만 문서를 반환한다.
 */
export function GET(request: Request) {
  const requestHeaders = headers()
  const host =
    requestHeaders.get('x-forwarded-host') ?? requestHeaders.get('host') ?? new URL(request.url).host
  const hostLower = host.toLowerCase()

  const teamId = process.env.APPLE_APP_LINK_TEAM_ID?.trim() || DEFAULT_TEAM_ID
  const bundleId = process.env.IOS_APP_BUNDLE_ID?.trim() || DEFAULT_BUNDLE
  const allowedHosts = parseCsv(process.env.IOS_APP_LINK_HOSTS)

  if (allowedHosts.length > 0 && !allowedHosts.includes(hostLower)) {
    return new Response('Not Found', { status: 404 })
  }

  const appId = `${teamId}.${bundleId}`
  const components = LOCALES.flatMap((locale) => [
    { '/': `/${locale}/auditions/*`, comment: 'Audition detail' },
    { '/': `/${locale}/auditions/*/vote`, comment: 'Audition vote' },
    { '/': `/${locale}/channel/*`, comment: 'Channel profile' },
    { '/': `/${locale}/register`, comment: 'Referral invite signup' },
  ])

  return Response.json(
    {
      applinks: {
        apps: [],
        details: [{ appID: appId, components }],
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
