import { relativeAgo } from './relativeAgo'

const now = new Date('2026-12-08T12:00:00Z')
it('buckets elapsed time', () => {
  expect(relativeAgo('2026-12-08T11:59:40Z', now)).toEqual({ unit: 'justNow', n: 0 })
  expect(relativeAgo('2026-12-08T11:30:00Z', now)).toEqual({ unit: 'minutes', n: 30 })
  expect(relativeAgo('2026-12-08T09:00:00Z', now)).toEqual({ unit: 'hours', n: 3 })
  expect(relativeAgo('2026-12-05T12:00:00Z', now)).toEqual({ unit: 'days', n: 3 })
  expect(relativeAgo('2026-11-20T12:00:00Z', now)).toEqual({ unit: 'weeks', n: 2 })
  expect(relativeAgo('2026-09-01T12:00:00Z', now)).toEqual({ unit: 'months', n: 3 })
  expect(relativeAgo('2024-12-01T12:00:00Z', now)).toEqual({ unit: 'years', n: 2 })
  expect(relativeAgo(null, now)).toBeNull()
})
