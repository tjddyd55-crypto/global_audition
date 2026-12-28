import { loadSocialProviderScripts } from '../socialLogin'

describe('loadSocialProviderScripts', () => {
  const originalGoogle = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID
  const originalApple = process.env.NEXT_PUBLIC_APPLE_CLIENT_ID

  afterEach(() => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = originalGoogle
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = originalApple
    document.getElementById('google-gsi')?.remove()
    document.getElementById('apple-id')?.remove()
  })

  it('injects Google and Apple SDK scripts when public client IDs are set', async () => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = 'google-web'
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = 'apple-web'
    const pending = loadSocialProviderScripts()
    const google = document.getElementById('google-gsi') as HTMLScriptElement
    const apple = document.getElementById('apple-id') as HTMLScriptElement
    expect(google?.src).toContain('accounts.google.com/gsi/client')
    expect(apple?.src).toContain('appleid.cdn-apple.com')
    google.dispatchEvent(new Event('load'))
    apple.dispatchEvent(new Event('load'))
    await pending
  })

  it('does not inject SDK scripts when public client IDs are unset', async () => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = ''
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = ''
    await loadSocialProviderScripts()
    expect(document.getElementById('google-gsi')).toBeNull()
    expect(document.getElementById('apple-id')).toBeNull()
  })
})
