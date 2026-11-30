import { resetPlatformPublicConfigCache, getPlatformPublicConfig } from './publicConfig'

describe('publicConfig', () => {
  afterEach(() => {
    resetPlatformPublicConfigCache()
    jest.restoreAllMocks()
  })

  it('caches successful config', async () => {
    const fetchMock = jest.spyOn(global, 'fetch').mockResolvedValue({
      ok: true,
      json: async () => ({ videoBilibiliEnabled: false }),
    } as Response)
    const first = await getPlatformPublicConfig()
    const second = await getPlatformPublicConfig()
    expect(first.videoBilibiliEnabled).toBe(false)
    expect(second.videoBilibiliEnabled).toBe(false)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })
})