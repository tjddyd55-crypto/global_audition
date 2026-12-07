import { formatCount, formatUsdAmount, formatWholeUsd } from '../currency'

describe('formatCount', () => {
  it('adds thousands separators', () => {
    expect(formatCount(3000)).toBe('3,000')
    expect(formatCount(1234567, 'ko')).toBe('1,234,567')
    expect(formatCount(-3000, 'ja')).toBe('-3,000')
  })
  it('always uses comma grouping regardless of app language', () => {
    for (const l of ['uz', 'mn', 'km', 'de', 'fr']) expect(formatCount(3000, l)).toBe('3,000')
    expect(formatUsdAmount(1234.5, 'uz')).toBe('1,234.50 USD')
    expect(formatWholeUsd(12000)).toBe('$12,000')
  })
  it('keeps small numbers and handles empty input', () => {
    expect(formatCount(0)).toBe('0')
    expect(formatCount(999, 'ko')).toBe('999')
    expect(formatCount(null)).toBe('—')
    expect(formatCount('3000', 'en')).toBe('3,000')
  })
})
