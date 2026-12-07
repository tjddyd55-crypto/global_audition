import { filterSelectOptions, selectedOptionLabel } from './selectOptions'

const options = [
  { value: 'KR', label: '대한민국' },
  { value: 'MN', label: '몽골' },
  { value: 'Asia/Seoul', label: 'Asia/Seoul (KST)' },
]

describe('selectOptions', () => {
  it('filters by label or value, ignoring case and spaces', () => {
    expect(filterSelectOptions(options, '  몽 ')).toEqual([options[1]])
    expect(filterSelectOptions(options, 'kr')).toEqual([options[0]])
    expect(filterSelectOptions(options, 'seoul')).toEqual([options[2]])
    expect(filterSelectOptions(options, '')).toEqual(options)
  })

  it('returns the selected label, the raw value for unknown, or null when empty', () => {
    expect(selectedOptionLabel(options, 'MN')).toBe('몽골')
    expect(selectedOptionLabel(options, 'ZZ')).toBe('ZZ')
    expect(selectedOptionLabel(options, '')).toBeNull()
  })
})
