import type { Metadata } from 'next'
import { headers } from 'next/headers'

const DEFAULT_OG_IMAGE = '/og/global-audition-vote.png'

export function requestOrigin(): string {
  const h = headers()
  const host = (h.get('x-forwarded-host') || h.get('host') || '').split(',')[0].trim()
  const proto = (h.get('x-forwarded-proto') || 'https').split(',')[0].trim()
  return host ? `${proto}://${host}` : ''
}

export async function fetchPublicJson(path: string, origin: string): Promise<Record<string, unknown> | null> {
  const base = (process.env.BACKEND_PROXY_ORIGIN || origin).replace(/\/+$/, '')
  if (!base) return null
  try {
    const res = await fetch(`${base}${path}`, { cache: 'no-store', headers: { Accept: 'application/json' } })
    if (!res.ok) return null
    const json = (await res.json()) as { data?: Record<string, unknown> } & Record<string, unknown>
    return (json.data ?? json) as Record<string, unknown>
  } catch {
    return null
  }
}

export function shareMetadata(opts: {
  locale: string
  title: string
  description: string
  path: string
  image?: string | null
  origin: string
}): Metadata {
  const image = opts.image?.trim() || DEFAULT_OG_IMAGE
  return {
    metadataBase: opts.origin ? new URL(opts.origin) : undefined,
    title: opts.title,
    description: opts.description,
    alternates: { canonical: opts.path },
    openGraph: {
      type: 'website',
      siteName: 'GLOBAL AUDITION',
      title: opts.title,
      description: opts.description,
      url: opts.path,
      locale: opts.locale,
      images: [{ url: image, alt: opts.title }],
    },
    twitter: { card: 'summary_large_image', title: opts.title, description: opts.description, images: [image] },
  }
}
