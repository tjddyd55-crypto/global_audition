import { getPrivacyDocument } from '../privacyContent'
import { getTermsDocument } from '../termsContent'
import { DEFAULT_OPERATOR } from '../operatorClient'
import { UI_LOCALES } from '@/shared/i18n/uiLocales'

describe('legal documents', () => {
  for (const locale of UI_LOCALES) {
    it(`privacy has sections for ${locale}`, () => {
      const doc = getPrivacyDocument(locale, DEFAULT_OPERATOR)
      expect(doc.title.trim().length).toBeGreaterThan(0)
      expect(doc.sections.length).toBeGreaterThan(0)
      expect(doc.legalNotice.length).toBeGreaterThan(0)
    })
    it(`terms has sections for ${locale}`, () => {
      const doc = getTermsDocument(locale, DEFAULT_OPERATOR)
      expect(doc.title.trim().length).toBeGreaterThan(0)
      expect(doc.sections.length).toBeGreaterThan(0)
    })
  }
})