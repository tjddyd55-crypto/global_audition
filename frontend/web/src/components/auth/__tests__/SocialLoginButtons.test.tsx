import { render, screen } from '@testing-library/react'
import { NextIntlClientProvider } from 'next-intl'
import SocialLoginButtons from '../SocialLoginButtons'
import en from '../../../../messages/en.json'

jest.mock('@/i18n.config', () => ({
  useRouter: () => ({ push: jest.fn() }),
}))

jest.mock('@/shared/api/auth', () => ({
  authApi: { socialLogin: jest.fn(), me: jest.fn() },
}))

function renderButtons() {
  return render(
    <NextIntlClientProvider locale="en" messages={en}>
      <SocialLoginButtons />
    </NextIntlClientProvider>,
  )
}

describe('SocialLoginButtons brand presentation', () => {
  const originalGoogle = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID
  const originalApple = process.env.NEXT_PUBLIC_APPLE_CLIENT_ID
  const originalFacebook = process.env.NEXT_PUBLIC_FACEBOOK_APP_ID

  beforeEach(() => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = 'google-web'
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = 'apple-web'
    process.env.NEXT_PUBLIC_FACEBOOK_APP_ID = 'facebook-web'
  })

  afterEach(() => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = originalGoogle
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = originalApple
    process.env.NEXT_PUBLIC_FACEBOOK_APP_ID = originalFacebook
    document.getElementById('google-gsi')?.remove()
    document.getElementById('apple-id')?.remove()
    document.getElementById('facebook-jssdk')?.remove()
  })

  it('renders official Google, Apple, and Facebook marks with brand labels', () => {
    renderButtons()

    const google = screen.getByRole('button', { name: en.auth.continueWithGoogle })
    const apple = screen.getByRole('button', { name: en.auth.continueWithApple })
    const facebook = screen.getByRole('button', { name: en.auth.continueWithFacebook })

    expect(google.querySelector('svg')).toHaveAttribute('aria-hidden', 'true')
    expect(apple.querySelector('svg')).toHaveAttribute('aria-hidden', 'true')
    expect(facebook.querySelector('svg')).toHaveAttribute('aria-hidden', 'true')

    const googleFills = [...google.querySelectorAll('path')].map((path) => path.getAttribute('fill'))
    expect(googleFills).toEqual(expect.arrayContaining(['#EA4335', '#4285F4', '#FBBC05', '#34A853']))
    expect(apple.querySelector('path')).toHaveAttribute('fill', '#FFFFFF')
    expect(facebook.querySelector('path')).toHaveAttribute('fill', '#FFFFFF')
  })

  it('applies official brand colors on each provider button', () => {
    renderButtons()

    expect(screen.getByTestId('social-brand-google').className).toContain('bg-white')
    expect(screen.getByTestId('social-brand-google').className).toContain('text-[#1F1F1F]')
    expect(screen.getByTestId('social-brand-google').className).toContain('border-[#DADCE0]')
    expect(screen.getByTestId('social-brand-apple').className).toContain('bg-black')
    expect(screen.getByTestId('social-brand-apple').className).toContain('text-white')
    expect(screen.getByTestId('social-brand-facebook').className).toContain('bg-[#1877F2]')
    expect(screen.getByTestId('social-brand-facebook').className).toContain('text-white')
  })
})
