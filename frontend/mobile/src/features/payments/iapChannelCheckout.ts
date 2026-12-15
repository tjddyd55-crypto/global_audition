import type { IapChannelName } from './iapCheckoutNotice'
import type { IapRuntime } from './iapApi'

export type ChannelCheckoutState = {
  /** Checkout may start on this channel. */
  checkoutAllowed: boolean
  /** This channel is in test/sandbox checkout mode (not LIVE). */
  testCheckoutAllowed: boolean
  liveCheckoutAllowed: boolean
}

/**
 * Per-channel checkout state. The legacy global `testCheckoutAllowed` also turns true when Apple sandbox
 * checkout (App Review / TestFlight) is available, so Google Play must not read it once the server sends
 * `googlePlayCheckoutAllowed`. iOS keeps the legacy behaviour, which already includes Apple sandbox checkout.
 */
export function channelCheckoutState(
  runtime: IapRuntime | undefined,
  channel: IapChannelName,
): ChannelCheckoutState {
  const live = Boolean(runtime?.liveCheckoutAllowed)
  const legacyTest = Boolean(runtime?.testCheckoutAllowed)
  if (channel === 'GOOGLE_PLAY' && typeof runtime?.googlePlayCheckoutAllowed === 'boolean') {
    const allowed = runtime.googlePlayCheckoutAllowed
    return { checkoutAllowed: allowed, testCheckoutAllowed: allowed && !live, liveCheckoutAllowed: live }
  }
  if (channel === 'APPLE_IAP' && typeof runtime?.appleCheckoutAllowed === 'boolean') {
    const allowed = runtime.appleCheckoutAllowed
    return {
      checkoutAllowed: allowed,
      testCheckoutAllowed: allowed && !live && legacyTest,
      liveCheckoutAllowed: live,
    }
  }
  return { checkoutAllowed: legacyTest || live, testCheckoutAllowed: legacyTest, liveCheckoutAllowed: live }
}
