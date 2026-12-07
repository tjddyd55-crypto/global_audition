import { languageDisplayName } from '../languageName'

describe('languageDisplayName', () => {
  it('names a language in the UI language', () => {
    expect(languageDisplayName('ko', 'ko')).toBe('한국어')
    expect(languageDisplayName('ko', 'en')).toBe('Korean')
    expect(languageDisplayName('zh-TW', 'en')).toMatch(/Chinese/)
  })

  it('returns the raw code for bad input and empty for nothing', () => {
    expect(languageDisplayName('not a tag!!', 'ko')).toBe('not a tag!!')
    expect(languageDisplayName('', 'ko')).toBe('')
    expect(languageDisplayName(null, 'ko')).toBe('')
  })
})
