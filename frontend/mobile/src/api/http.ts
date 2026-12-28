import { API_BASE_URL } from '../config/env'
import { clearSession, getAccessToken } from '../auth/secureSession'
import { getRuntimeLocale } from '../i18n/runtime'
import { mapApiError } from './errorMessage'
import { readApiErrorMessage } from './unwrap'

export class ApiError extends Error {
  readonly status: number
  readonly body: unknown

  constructor(status: number, message: string, body: unknown) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

type RequestOptions = {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  query?: Record<string, string | number | boolean | null | undefined>
  body?: unknown
  formData?: FormData
  auth?: boolean
}

function buildUrl(path: string, query?: RequestOptions['query']): string {
  const suffix = path.startsWith('/') ? path : `/${path}`
  const url = new URL(`${API_BASE_URL}${suffix}`)
  if (!query) return url.toString()
  for (const [key, value] of Object.entries(query)) {
    if (value == null || value === '') continue
    url.searchParams.set(key, String(value))
  }
  if (!url.searchParams.has('locale')) {
    url.searchParams.set('locale', getRuntimeLocale())
  }
  return url.toString()
}

function isPublicAuthPath(path: string): boolean {
  return (
    path.includes('/auth/login') ||
    path.includes('/auth/signup') ||
    path.includes('/auth/social/') ||
    path.includes('/auth/recover/') ||
    path.includes('/auth/recovery-requests')
  )
}

const REQUEST_TIMEOUT_MS = 20_000

async function fetchWithTimeout(url: string, init: RequestInit): Promise<Response> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
  try {
    return await fetch(url, { ...init, signal: controller.signal })
  } catch (error) {
    if (error instanceof Error && error.name === 'AbortError') {
      const message = getRuntimeLocale() === 'ko'
        ? '네트워크 응답이 지연되어 요청을 중단했습니다.'
        : 'The request timed out. Check the network and try again.'
      throw new ApiError(0, message, null)
    }
    throw error
  } finally {
    clearTimeout(timer)
  }
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = {
    Accept: 'application/json',
    'X-Content-Locale': getRuntimeLocale(),
  }
  const token = options.auth === false ? null : await getAccessToken()
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }

  let body: BodyInit | undefined
  if (options.formData) {
    body = options.formData
  } else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(options.body)
  }

  const response = await fetchWithTimeout(buildUrl(path, options.query), {
    method: options.method ?? 'GET',
    headers,
    body,
  })

  const text = await response.text()
  const parsed: unknown = text ? parseJson(text) : null

  if (response.status === 401 && token && !isPublicAuthPath(path)) {
    await clearSession()
  }

  if (!response.ok) {
    throw new ApiError(response.status, mapApiError(parsed, readApiErrorMessage(parsed, `요청에 실패했습니다 (${response.status})`)), parsed)
  }

  return parsed as T
}

function parseJson(text: string): unknown {
  try {
    return JSON.parse(text) as unknown
  } catch {
    return text
  }
}
