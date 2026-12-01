import ko from '../../../../messages/ko.json'
import en from '../../../../messages/en.json'
import mn from '../../../../messages/mn.json'
import km from '../../../../messages/km.json'
import uz from '../../../../messages/uz.json'
import ja from '../../../../messages/ja.json'
import zhCN from '../../../../messages/zh-CN.json'
import zhTW from '../../../../messages/zh-TW.json'

const catalogs = [
  ['ko', ko],
  ['en', en],
  ['mn', mn],
  ['km', km],
  ['uz', uz],
  ['ja', ja],
  ['zh-CN', zhCN],
  ['zh-TW', zhTW],
] as const

const requiredKeys = [
  'notifications.auditionCancelRefundTitle',
  'notifications.auditionCancelRefundBody',
  'agency.cancelAuditionTitle',
  'myApplications.refundSummary',
  'myApplications.auditionCancelled',
] as const

function readPath(tree: unknown, dotted: string): unknown {
  return dotted.split('.').reduce<unknown>((acc, part) => {
    if (acc && typeof acc === 'object' && part in (acc as Record<string, unknown>)) {
      return (acc as Record<string, unknown>)[part]
    }
    return undefined
  }, tree)
}

const kmCancelKeys = [
  'agency.cancelAuditionTitle',
  'myApplications.refundSummary',
  'notifications.auditionCancelRefundBody',
] as const

describe('audition cancel refund i18n', () => {
  it('km and uz are localized (not English placeholders)', () => {
  for (const [locale, tree] of [
      ['km', km],
      ['uz', uz],
    ] as const) {
      for (const key of kmCancelKeys) {
        const localized = String(readPath(tree, key))
        const english = String(readPath(en, key))
        expect(localized).not.toBe(english)
        expect(localized.length).toBeGreaterThan(0)
      }
    }
  })

  it('defines cancel-refund copy in all eight UI catalogs', () => {
    for (const [locale, tree] of catalogs) {
      for (const key of requiredKeys) {
        const value = readPath(tree, key)
        expect(typeof value).toBe('string')
        expect(String(value).trim().length).toBeGreaterThan(0)
      }
    }
  })
})