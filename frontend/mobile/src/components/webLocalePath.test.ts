import { localizeWebPath, webLocaleFor } from './webLocalePath'

const UI = ['ko', 'en', 'mn', 'km', 'uz', 'zh-CN', 'zh-TW', 'ja']

describe('localizeWebPath', () => {
  it('replaces an existing locale segment and keeps query/hash', () => {
    expect(localizeWebPath('/ko/my/auditions', 'en', UI)).toBe('/en/my/auditions')
    expect(localizeWebPath('/zh-TW/auditions/1?tab=a#x', 'mn', UI)).toBe('/mn/auditions/1?tab=a#x')
  })

  it('leaves paths without a locale segment, absolute URLs and empty input alone', () => {
    expect(localizeWebPath('/admin/super/agencies', 'en', UI)).toBe('/admin/super/agencies')
    expect(localizeWebPath('https://example.com/ko/x', 'en', UI)).toBe('https://example.com/ko/x')
    expect(localizeWebPath('/ko', 'mn', UI)).toBe('/mn')
    expect(localizeWebPath(undefined, 'en', UI)).toBeUndefined()
  })
})

describe('webLocaleFor', () => {
  it('uses the agency locale for agencies and the app locale otherwise', () => {
    expect(webLocaleFor(true, 'en', 'ko', UI)).toBe('ko')
    expect(webLocaleFor(false, 'mn', 'ko', UI)).toBe('mn')
    expect(webLocaleFor(false, 'es', 'ko', UI)).toBe('ko')
  })
})
