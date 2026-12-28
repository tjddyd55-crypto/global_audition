import { socialSignupPhase } from './socialSignupPhase'
import type { SocialSignupDraft } from './socialAuth'

const draft: SocialSignupDraft = {
  signupTicket: 'ticket',
  email: 'user@example.com',
  name: 'User',
  privateRelay: false,
  provider: 'GOOGLE',
}

describe('socialSignupPhase', () => {
  it('shows the one-time recovery code even after the signup draft is cleared', () => {
    expect(socialSignupPhase('ABCD-2345', null)).toBe('recovery')
    expect(socialSignupPhase('ABCD-2345', draft)).toBe('recovery')
  })

  it('shows the expired screen only when there is no recovery code and no draft', () => {
    expect(socialSignupPhase(null, null)).toBe('expired')
    expect(socialSignupPhase(null, draft)).toBe('form')
  })
})
