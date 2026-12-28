import type { ReactNode } from 'react'
import { render, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { NextIntlClientProvider } from 'next-intl'
import en from '../../../../../../../messages/en.json'
import AccountDeletionPage from '../page'

jest.mock('@/i18n.config', () => ({
  useRouter: () => ({ replace: jest.fn() }),
}))

jest.mock('@/shared/auth/authStore', () => ({
  useAuthStore: (selector: (state: { clearAuth: () => void }) => unknown) => selector({ clearAuth: jest.fn() }),
}))

const eligibility = jest.fn()

jest.mock('@/shared/api/accountDeletion', () => ({
  accountDeletionApi: {
    eligibility: () => eligibility(),
    delete: jest.fn(),
  },
}))

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <NextIntlClientProvider locale="en" messages={en}>
        <AccountDeletionPage />
      </NextIntlClientProvider>
    </QueryClientProvider> as ReactNode,
  )
}

describe('account deletion social SDK loading', () => {
  const originalGoogle = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID
  const originalApple = process.env.NEXT_PUBLIC_APPLE_CLIENT_ID

  beforeEach(() => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = 'google-web'
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = 'apple-web'
    eligibility.mockReset()
  })

  afterEach(() => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = originalGoogle
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = originalApple
    document.getElementById('google-gsi')?.remove()
    document.getElementById('apple-id')?.remove()
  })

  it('loads Google and Apple SDK scripts when a social-only account opens deletion directly', async () => {
    eligibility.mockResolvedValue({
      allowed: true,
      blockers: [],
      creditBalance: 0,
      creditForfeitRequired: false,
      role: 'APPLICANT',
      passwordRequired: false,
    })
    renderPage()
    await waitFor(() => {
      expect(document.getElementById('google-gsi')).not.toBeNull()
      expect(document.getElementById('apple-id')).not.toBeNull()
    })
  })

  it('does not load social SDK scripts for password accounts', async () => {
    eligibility.mockResolvedValue({
      allowed: true,
      blockers: [],
      creditBalance: 0,
      creditForfeitRequired: false,
      role: 'APPLICANT',
      passwordRequired: true,
    })
    renderPage()
    await waitFor(() => expect(eligibility).toHaveBeenCalled())
    expect(document.getElementById('google-gsi')).toBeNull()
    expect(document.getElementById('apple-id')).toBeNull()
  })
})
