import type { ReactNode } from 'react'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { NextIntlClientProvider } from 'next-intl'
import ko from '../../../../../messages/ko.json'
import ApplicantManagementHeader from '../ApplicantManagementHeader'
import { ApplicantRowMemo } from '../ApplicantRowMemo'

jest.mock('@/i18n.config', () => ({
  Link: ({ children, href }: { children: ReactNode; href: string }) => <a href={href}>{children}</a>,
}))
jest.mock('sonner', () => ({ toast: { success: jest.fn(), error: jest.fn() } }))

describe('지원자 관리 헤더', () => {
  it('고정하지 않고, 긴 설명은 2줄로 접었다가 더보기로 펼친다', () => {
    const { container } = render(
      <NextIntlClientProvider locale="ko" messages={ko}>
        <ApplicantManagementHeader backHref="/x" backLabel="뒤로" title="오디션" subtitle={'긴 설명 '.repeat(30)} applicantTotalCount={3} />
      </NextIntlClientProvider>,
    )
    expect(container.innerHTML).not.toContain('sticky')
    expect(screen.getByTestId('applicant-total').textContent).toContain('총 지원자 3명')
    expect(screen.getByTestId('applicant-subtitle').className).toContain('line-clamp-2')
    fireEvent.click(screen.getByRole('button', { name: ko.video.more }))
    expect(screen.getByTestId('applicant-subtitle').className).not.toContain('line-clamp-2')
    expect(screen.getByRole('button', { name: ko.video.collapse })).toBeTruthy()
  })
})

describe('지원자 행 내부 메모', () => {
  it('관심 등록 전에는 메모를 열 수 없다', () => {
    render(<ApplicantRowMemo name="A" starred={false} memo={null} onSave={jest.fn()} />)
    expect(screen.queryByRole('button')).toBeNull()
  })

  it('관심 지원자는 행에서 바로 메모를 저장한다', async () => {
    const onSave = jest.fn().mockResolvedValue(undefined)
    render(<ApplicantRowMemo name="A" starred memo={null} onSave={onSave} />)
    fireEvent.click(screen.getByRole('button', { name: '+ 메모' }))
    fireEvent.change(screen.getByLabelText('A 내부 메모'), { target: { value: '보컬 좋음' } })
    fireEvent.click(screen.getByRole('button', { name: '저장' }))
    await waitFor(() => expect(onSave).toHaveBeenCalledWith('보컬 좋음'))
  })
})
