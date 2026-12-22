import en from '../../../../../messages/en.json'
import ja from '../../../../../messages/ja.json'
import km from '../../../../../messages/km.json'
import ko from '../../../../../messages/ko.json'
import mn from '../../../../../messages/mn.json'
import uz from '../../../../../messages/uz.json'
import zhCN from '../../../../../messages/zh-CN.json'
import zhTW from '../../../../../messages/zh-TW.json'
import { UI_LOCALES } from '@/shared/i18n/uiLocales'

const catalogs = {
  ko,
  en,
  mn,
  km,
  uz,
  'zh-CN': zhCN,
  'zh-TW': zhTW,
  ja,
} as const

const requiredSupportKeys = [
  'title',
  'intro',
  'serviceTitle',
  'serviceBody',
  'accountTitle',
  'accountBody',
  'auditionTitle',
  'auditionBody',
  'creditsTitle',
  'creditsBody',
  'refundTitle',
  'refundBody',
  'deletionTitle',
  'deletionBody',
  'deletionLink',
  'legalTitle',
  'privacyLink',
  'termsLink',
  'emailLabel',
] as const

describe('support page copy', () => {
  it('covers every official UI locale', () => {
    expect(Object.keys(catalogs).sort()).toEqual([...UI_LOCALES].sort())
  })

  for (const locale of UI_LOCALES) {
    it(`has support copy and footer link for ${locale}`, () => {
      const catalog = catalogs[locale]
      for (const key of requiredSupportKeys) {
        expect(catalog.support[key].trim().length).toBeGreaterThan(0)
      }
      expect(catalog.footer.support.trim().length).toBeGreaterThan(0)
    })
  }
})
