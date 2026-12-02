/**
 * @jest-environment node
 */

jest.mock('next/headers', () => ({
  headers: () => new Headers(),
}))

describe('apple-app-site-association route', () => {
  const originalTeamId = process.env.APPLE_APP_LINK_TEAM_ID

  afterEach(() => {
    if (originalTeamId === undefined) {
      delete process.env.APPLE_APP_LINK_TEAM_ID
    } else {
      process.env.APPLE_APP_LINK_TEAM_ID = originalTeamId
    }
    jest.resetModules()
  })

  it('returns 404 when team id is unset', async () => {
    delete process.env.APPLE_APP_LINK_TEAM_ID
    jest.resetModules()
    const { GET } = await import('../route')
    const res = await GET(new Request('https://example.com/.well-known/apple-app-site-association'))
    expect(res.status).toBe(404)
  })

  it('returns applinks JSON when team id is set on preview host', async () => {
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