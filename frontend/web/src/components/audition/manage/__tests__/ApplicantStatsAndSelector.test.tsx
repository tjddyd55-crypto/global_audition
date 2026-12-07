import { render, screen } from '@testing-library/react'
import { NextIntlClientProvider } from 'next-intl'
import ko from '../../../../../messages/ko.json'
import ApplicantStatsGrid from '../ApplicantStatsGrid'
import MyApplicantsAuditionSelector from '../../../agency/applicants/MyApplicantsAuditionSelector'

const wrap = (ui: React.ReactNode) => render(<NextIntlClientProvider locale="ko" messages={ko}>{ui}</NextIntlClientProvider>)

describe('지원자 관리 요약·공고 선택', () => {
  it('지원 현황을 한 줄 요약으로 보여 준다', () => {
    wrap(<ApplicantStatsGrid stats={{ total: 3, submitted: 1, reviewing: 1, accepted: 1, rejected: 0 }} />)
    const stats = screen.getByTestId('applicant-stats')
    expect(stats.className).not.toContain('grid-cols')
    expect(stats.textContent).toContain('3')
  })

  it('공고가 하나면 잘리는 드롭다운을 숨기고, 여러 개면 선택한 제목을 줄바꿈해 다시 보여 준다', () => {
    const one = [{ id: 'a', title: '아주 긴 오디션 제목 '.repeat(4), status: 'OPEN' }]
    const { container } = wrap(<MyApplicantsAuditionSelector auditions={one} value="a" onChange={() => {}} />)
    expect(container.querySelector('select')).toBeNull()
    const two = [...one, { id: 'b', title: '두 번째', status: 'OPEN' }]
    wrap(<MyApplicantsAuditionSelector auditions={two} value="a" onChange={() => {}} />)
    expect(screen.getByTestId('selected-audition-title').textContent).toContain('아주 긴 오디션 제목')
    expect(screen.queryByText(/\(OPEN\)/)).toBeNull()
  })
})
