import { strongSegments } from './strongSegments'

describe('strongSegments', () => {
  it('splits <strong> markup into bold segments without leaking tags', () => {
    expect(strongSegments('이 코드는 <strong>지금 한 번만</strong> 보여 줍니다.')).toEqual([
      { text: '이 코드는 ', strong: false },
      { text: '지금 한 번만', strong: true },
      { text: ' 보여 줍니다.', strong: false },
    ])
  })

  it('returns plain text unchanged', () => {
    expect(strongSegments('plain')).toEqual([{ text: 'plain', strong: false }])
  })
})
