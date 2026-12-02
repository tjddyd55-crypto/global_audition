import { parseCreditReturnPath } from './creditReturnPath'

describe('parseCreditReturnPath', () => {
  it('allows audition apply paths only', () => {
    const id = '00000010-0000-4000-8000-000000000010'
    expect(parseCreditReturnPath(`/auditions/${id}/apply`)).toBe(`/auditions/${id}/apply`)
    expect(parseCreditReturnPath(encodeURIComponent(`/auditions/${id}/apply`))).toBe(`/auditions/${id}/apply`)
  })

  it('rejects other targets', () => {
    expect(parseCreditReturnPath('/credits')).toBeNull()
    expect(parseCreditReturnPath('https://evil.test/x')).toBeNull()
    expect(parseCreditReturnPath('/auditions/x/other')).toBeNull()
  })
})