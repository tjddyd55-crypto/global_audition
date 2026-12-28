import { loadSocialProviderScripts } from '../socialLogin'

describe('loadSocialProviderScripts', () => {
  const originalGoogle = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID
  const originalApple = process.env.NEXT_PUBLIC_APPLE_CLIENT_ID
  const originalFacebook = process.env.NEXT_PUBLIC_FACEBOOK_APP_ID

  afterEach(() => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = originalGoogle
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = originalApple
    process.env.NEXT_PUBLIC_FACEBOOK_APP_ID = originalFacebook
    document.getElementById('google-gsi')?.remove()
    document.getElementById('apple-id')?.remove()
    document.getElementById('facebook-jssdk')?.remove()
  })

  it('injects Google, Apple, and Facebook SDK scripts when public client IDs are set', async () => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = 'google-web'
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = 'apple-web'
    process.env.NEXT_PUBLIC_FACEBOOK_APP_ID = 'facebook-web'
    const pending = loadSocialProviderScripts()
    const google = document.getElementById('google-gsi') as HTMLScriptElement
    const apple = document.getElementById('apple-id') as HTMLScriptElement
    const facebook = document.getElementById('facebook-jssdk') as HTMLScriptElement
    expect(google?.src).toContain('accounts.google.com/gsi/client')
    expect(apple?.src).toContain('appleid.cdn-apple.com')
    expect(facebook?.src).toContain('connect.facebook.net')
    google.dispatchEvent(new Event('load'))
    apple.dispatchEvent(new Event('load'))
    facebook.dispatchEvent(new Event('load'))
    await pending
  })

  it('does not inject SDK scripts when public client IDs are unset', async () => {
    process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID = ''
    process.env.NEXT_PUBLIC_APPLE_CLIENT_ID = ''
    process.env.NEXT_PUBLIC_FACEBOOK_APP_ID = ''
    await loadSocialProviderScripts()
    expect(document.getElementById('google-gsi')).toBeNull()
    expect(document.getElementById('apple-id')).toBeNull()
    expect(document.getElementById('facebook-jssdk')).toBeNull()
  })
})
