import i18n, { use as registerI18nPlugin } from 'i18next'
import { initReactI18next } from 'react-i18next'
import ko from '../../../web/messages/ko.json'
import en from '../../../web/messages/en.json'
import mn from '../../../web/messages/mn.json'
import km from '../../../web/messages/km.json'
import uz from '../../../web/messages/uz.json'
import simplifiedChinese from '../../../web/messages/zh-CN.json'
import traditionalChinese from '../../../web/messages/zh-TW.json'
import ja from '../../../web/messages/ja.json'
import { nativeTranslationResources } from './catalogs'
import { applyIapCheckoutCopy } from './iapCheckoutCopy'
import { DEFAULT_LOCALE, DEVICE_FALLBACK, PRIMARY_LOCALES } from './runtime'

const resources = applyIapCheckoutCopy(nativeTranslationResources(
  en as Record<string, unknown>,
  ko as Record<string, unknown>,
  mn as Record<string, unknown>,
  km as Record<string, unknown>,
  uz as Record<string, unknown>,
  simplifiedChinese,
  traditionalChinese,
  ja,
))

void registerI18nPlugin.call(i18n, initReactI18next).init({
  resources,
  lng: DEFAULT_LOCALE,
  fallbackLng: DEVICE_FALLBACK,
  supportedLngs: [...PRIMARY_LOCALES],
  load: 'currentOnly',
  compatibilityJSON: 'v4',
  interpolation: { escapeValue: false, prefix: '{', suffix: '}' },
  returnNull: false,
})

export default i18n
