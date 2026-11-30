export type PlatformPublicConfig = {
  videoBilibiliEnabled: boolean
}

let cached: PlatformPublicConfig | null = null

export async function getPlatformPublicConfig(): Promise<PlatformPublicConfig> {
  if (cached) return cached
  try {
    const res = await fetch('/api/public/config', { credentials: 'include' })
    if (!res.ok) {
      cached = { videoBilibiliEnabled: true }
      return cached
    }
    const json = (await res.json()) as Partial<PlatformPublicConfig>
    cached = { videoBilibiliEnabled: json.videoBilibiliEnabled !== false }
    return cached
  } catch {
    cached = { videoBilibiliEnabled: true }
    return cached
  }
}

export function resetPlatformPublicConfigCache(): void {
  cached = null
}