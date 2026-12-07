import { formatCount } from '../currency'

describe('formatCount', () => {
  it('adds thousands separators', () => {
    expect(formatCount(3000)).toBe('3,000')
    expect(formatCount(1234567, 'ko')).toBe('1,234,567')
    expect(formatCount(-3000, 'ja')).toBe('-3,000')
  })
  it('keeps small numbers and handles empty input', () => {
    expect(formatCount(0)).toBe('0')
    expect(formatCount(999, 'ko')).toBe('999')
    expect(formatCount(null)).toBe('—')
    expect(formatCount('3000', 'en')).toBe('3,000')
  })
})
