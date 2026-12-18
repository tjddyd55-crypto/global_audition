import { localizePosting, localizeProfile, localizeCareer } from './publicFields'
import type { AuditionDto, PublicChannelDetail, ChannelCareerRow } from '../api/types'

const posting = { qualifications: ['자격'], schedules: ['일정'], benefits: ['계약', '교육'], location: '서울', agencyName: 'ABC' } as AuditionDto
const profile: PublicChannelDetail = { userId: 'id', nickname: 'K', introText: 'hello', shortBio: 'hello', careerText: 'Singer', channelDescription: 'music' }
const view = { showingOriginal: false, fields: { qualifications: 'Eligibility', schedules: 'Schedule', benefits: 'Contract\nTraining', location: 'Seoul' } }

test('uses the four translated posting fields and preserves identities', () => {
  expect(localizePosting(posting, view)).toEqual({ ...posting, qualifications: ['Eligibility'], schedules: ['Schedule'], benefits: ['Contract', 'Training'], location: 'Seoul' })
})

test('does not drop a list row, replace a manual translation or display a stale result', () => {
  expect(localizePosting(posting, { ...view, fields: { benefits: 'Contract' } })).toEqual(posting)
  expect(localizePosting(posting, { ...view, stale: true })).toEqual(posting)
  expect(localizePosting(posting, { ...view, showingOriginal: true })).toEqual(posting)
  const manual = { ...posting, translationOrigin: 'MANUAL' }
  expect(localizePosting(manual, view)).toBe(manual)
})

test('uses intro and channel translations independently without restoring hidden fields', () => {
  const translated = localizeProfile(profile, { showingOriginal: false, fields: {
    introText: '你好', shortBio: '你好', careerText: '歌手', nickname: 'X', talents: 'hidden',
  } }, { showingOriginal: false, fields: { description: '音樂' } })
  expect(translated.introText).toBe('你好')
  expect(translated.shortBio).toBe('你好')
  expect(translated.careerText).toBe('歌手')
  expect(translated.channelDescription).toBe('音樂')
  expect(translated.nickname).toBe('K')
  expect(translated.talents).toBeUndefined()
  expect(localizeProfile(profile, null).introText).toBe('hello')
})

test('preserves the career organization', () => {
  const row = { title: 'Singer', organization: 'ABC' } as ChannelCareerRow
  expect(localizeCareer(row, { showingOriginal: false, fields: { title: '歌手', organization: 'X' } })).toEqual({ ...row, title: '歌手' })
})
