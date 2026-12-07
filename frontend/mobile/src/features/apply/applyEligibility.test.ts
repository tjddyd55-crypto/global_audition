import { eligibilityRangeText, isIneligible } from './applyEligibilityCopy'

const t = (key: string, v?: Record<string, unknown>) => `${key}:${JSON.stringify(v ?? {})}`

describe('apply eligibility copy', () => {
  it('prefers the birth-year range and falls back to ages', () => {
    expect(eligibilityRangeText({ status: 'INELIGIBLE', birthYearFrom: 2003, birthYearTo: 2012, minAge: 14, maxAge: 24 }, t))
      .toBe('apply.ageRangeBirthYears:{"from":2003,"to":2012}')
    expect(eligibilityRangeText({ status: 'INELIGIBLE', minAge: 14, maxAge: 24 }, t)).toBe('apply.ageRangeAges:{"min":14,"max":24}')
    expect(eligibilityRangeText({ status: 'UNKNOWN' }, t)).toBe('')
  })

  it('only blocks on a clear INELIGIBLE', () => {
    expect(isIneligible({ status: 'INELIGIBLE' })).toBe(true)
    expect(isIneligible({ status: 'UNKNOWN' })).toBe(false)
    expect(isIneligible(undefined)).toBe(false)
  })
})
