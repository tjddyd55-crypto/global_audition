import { fireEvent, render, screen } from '@testing-library/react'
import { NextIntlClientProvider } from 'next-intl'
import ko from '../../../../../messages/ko.json'
import ApplicantDetailActionBar from '../detail/ApplicantDetailActionBar'
import { ApplicantRowMemo } from '../ApplicantRowMemo'

const wrap = (ui: React.ReactNode) => render(<NextIntlClientProvider locale="ko" messages={ko}>{ui}</NextIntlClientProvider>)

describe('지원자 상세 상태 버튼·행 메모', () => {
  it('현재 상태 버튼은 비활성, 다른 상태만 누를 수 있다', () => {
    const onChange = jest.fn()
    wrap(<ApplicantDetailActionBar currentStatus="REVIEWING" patching={false} onRequestStatusChange={onChange} />)
    const current = screen.getByTestId('status-action-REVIEWING') as HTMLButtonElement
    expect(current.disabled).toBe(true)
    expect(current.getAttribute('aria-pressed')).toBe('true')
    fireEvent.click(current)
    expect(onChange).not.toHaveBeenCalled()
    expect((screen.getByTestId('status-action-APPROVED') as HTMLButtonElement).disabled).toBe(false)
  })

  it('메모 편집기는 행 위에 겹쳐 뜨고 자동완성을 끈다', () => {
    wrap(<ApplicantRowMemo name="박성용" starred memo={null} onSave={async () => {}} />)
    fireEvent.click(screen.getByRole('button'))
    const editor = screen.getByTestId('row-memo-editor')
    expect(editor.className).toContain('absolute')
    expect(editor.querySelector('textarea')?.getAttribute('autocomplete')).toBe('off')
  })
})
