/**
 * @jest-environment node
 */

jest.mock('next/headers', () => ({
  headers: () => new Headers(),
}))

describe('apple-app-site-association route', () => {
  const originalTeamId = process.env.APPLE_APP_LINK_TEAM_ID
  const originalHosts = process.env.IOS_APP_LINK_HOSTS

  afterEach(() => {
    restore('APPLE_APP_LINK_TEAM_ID', originalTeamId)
    restore('IOS_APP_LINK_HOSTS', originalHosts)
    jest.resetModules()
  })

  it('serves the default team and bundle when env is unset', async () => {
    delete process.env.APPLE_APP_LINK_TEAM_ID
    delete process.env.IOS_APP_LINK_HOSTS
    jest.resetModules()
    const { GET } = await import('../route')
    const res = await GET(new Request('https://example.com/.well-known/apple-app-site-association'))
    expect(res.status).toBe(200)
    const body = await res.json()
    expect(body.applinks.details[0].appID).toBe('HVK2UWPBY9.com.globalaudition.app')
    expect(body.applinks.details[0].components).toEqual(
      expect.arrayContaining([{ '/': '/ko/register', comment: 'Referral invite signup' }]),
    )
  })

  it('returns applinks JSON when team id is set', async () => {
    process.env.APPLE_APP_LINK_TEAM_ID = 'TEAM123'
    jest.resetModules()
    const { GET } = await import('../route')
    const res = await GET(
      new Request('https://frontend-develop-3d3e.up.railway.app/.well-known/apple-app-site-association'),
    )
    expect(res.status).toBe(200)
    const body = await res.json()
    expect(body.applinks.details[0].appID).toBe('TEAM123.com.globalaudition.app')
  })
})

function restore(key: string, value: string | undefined) {
  if (value === undefined) delete process.env[key]
  else process.env[key] = value
}
