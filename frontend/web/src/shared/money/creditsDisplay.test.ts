import { expectedCreditBalance } from './creditsDisplay'

describe('expected credit balance', () => {
  it('adds the package credits to the current credit balance and ignores points', () => {
    expect(expectedCreditBalance(2, 5, 0)).toBe(7)
    expect(expectedCreditBalance(0, 150, 0)).toBe(150)
  })
})
