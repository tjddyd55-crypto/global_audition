import { resetPlatformPublicConfigCache, getPlatformPublicConfig } from './publicConfig'

describe('publicConfig', () => {
  const originalFetch = globalThis.fetch

  afterEach(() => {
    resetPlatformPublicConfigCache()
    globalThis.fetch = originalFetch
    jest.restoreAllMocks()
  })

  it('caches successful config', async () => {
    const fetchMock = jest.fn().mockResolvedValue({
      ok: true,
      json: async () => ({ videoBilibiliEnabled: false }),
    })
    globalThis.fetch = fetchMock as typeof fetch
    const first = await getPlatformPublicConfig()
    const second = await getPlatformPublicConfig()
    expect(first.videoBilibiliEnabled).toBe(false)
    expect(second.videoBilibiliEnabled).toBe(false)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })
})