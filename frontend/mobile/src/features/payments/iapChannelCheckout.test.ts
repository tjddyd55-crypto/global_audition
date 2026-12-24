import { channelCheckoutState } from './iapChannelCheckout'
import type { IapRuntime } from './iapApi'

const prodAppleSandbox: IapRuntime = {
  testCheckoutAllowed: true,
  liveCheckoutAllowed: false,
  appleSandboxCheckoutAllowed: true,
  googlePlayCheckoutAllowed: false,
  appleCheckoutAllowed: true,
  googleConfigured: true,
  appleConfigured: true,
}

describe('channelCheckoutState', () => {
  it('Android does not treat Apple sandbox checkout as Google Play checkout', () => {
    expect(channelCheckoutState(prodAppleSandbox, 'GOOGLE_PLAY')).toEqual({
      checkoutAllowed: false,
      testCheckoutAllowed: false,
      liveCheckoutAllowed: false,
    })
  })

  it('iOS keeps sandbox checkout for App Review', () => {
    expect(channelCheckoutState(prodAppleSandbox, 'APPLE_IAP')).toEqual({
      checkoutAllowed: true,
      testCheckoutAllowed: true,
      liveCheckoutAllowed: false,
    })
  })

  it('Android uses Google Play checkout when the server enables it', () => {
    const runtime = { ...prodAppleSandbox, googlePlayCheckoutAllowed: true, liveCheckoutAllowed: true }
    expect(channelCheckoutState(runtime, 'GOOGLE_PLAY')).toEqual({
      checkoutAllowed: true,
      testCheckoutAllowed: false,
      liveCheckoutAllowed: true,
    })
  })

  it('Android stays closed when public runtime keeps Google checkout off', () => {
    const runtime = {
      ...prodAppleSandbox,
      googlePlayCheckoutAllowed: false,
      googlePlayTestCheckoutAllowed: true,
    }
    expect(channelCheckoutState(runtime, 'GOOGLE_PLAY').checkoutAllowed).toBe(false)
  })

  it('Android opens checkout only when the signed-in runtime allows Google Play', () => {
    const runtime = {
      ...prodAppleSandbox,
      googlePlayCheckoutAllowed: true,
      googlePlayTestCheckoutAllowed: true,
      liveCheckoutAllowed: false,
    }
    expect(channelCheckoutState(runtime, 'GOOGLE_PLAY')).toEqual({
      checkoutAllowed: true,
      testCheckoutAllowed: true,
      liveCheckoutAllowed: false,
    })
  })

  it('falls back to the legacy flags on servers without per-channel fields', () => {
    const legacy: IapRuntime = { testCheckoutAllowed: true, liveCheckoutAllowed: false, googleConfigured: true, appleConfigured: true }
    expect(channelCheckoutState(legacy, 'GOOGLE_PLAY').checkoutAllowed).toBe(true)
    expect(channelCheckoutState(undefined, 'APPLE_IAP').checkoutAllowed).toBe(false)
  })
})
