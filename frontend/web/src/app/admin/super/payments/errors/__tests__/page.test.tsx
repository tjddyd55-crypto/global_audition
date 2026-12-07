import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { superAdminApi } from '@/shared/api/superAdmin'
import PaymentErrorsPage from '../page'

jest.mock('@/shared/api/superAdmin', () => ({
  superAdminApi: {
    listPaymentErrors: jest.fn(),
    reprocessPaymentError: jest.fn(),
    resolvePaymentError: jest.fn(),
  },
}))

const list = superAdminApi.listPaymentErrors as jest.Mock
const resolve = superAdminApi.resolvePaymentError as jest.Mock

const openRow = {
  id: 'err-1',
  orderNo: null,
  providerId: 'GOOGLE_PLAY',
  code: 'RTDN_AUTH_INVALID',
  message: 'Pub/Sub auth failed',
  retryable: false,
  processStatus: 'OPEN',
  createdAt: '2026-12-01T00:00:00Z',
}

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <PaymentErrorsPage />
    </QueryClientProvider>,
  )
}

describe('결제 오류 확인 처리', () => {
  beforeEach(() => {
    list.mockReset()
    resolve.mockReset()
    list.mockResolvedValue([openRow, { ...openRow, id: 'err-2', processStatus: 'RESOLVED', resolutionReason: '이미 닫음' }])
  })

  it('사유를 입력해야 열린 오류만 확인 처리할 수 있고 한국어 상태를 보여 준다', async () => {
    resolve.mockResolvedValue({ id: 'err-1', processStatus: 'RESOLVED' })
    renderPage()
    expect(await screen.findByText('처리 대기')).toBeTruthy()
    expect(screen.getByText('확인 처리됨')).toBeTruthy()
    const buttons = screen.getAllByRole('button', { name: '확인 처리' }) as HTMLButtonElement[]
    expect(buttons[0].disabled).toBe(true)
    expect(buttons[1].disabled).toBe(true)

    fireEvent.change(screen.getByPlaceholderText(/원인 수정 후/), { target: { value: '원인 수정 후 재발 없음' } })
    expect(buttons[0].disabled).toBe(false)
    expect(buttons[1].disabled).toBe(true)
    fireEvent.click(buttons[0])
    await waitFor(() => expect(resolve).toHaveBeenCalledWith('err-1', '원인 수정 후 재발 없음'))
    expect(await screen.findByText(/확인 처리했습니다/)).toBeTruthy()
  })

  it('서버 오류 코드는 한국어로 보여 준다', async () => {
    resolve.mockRejectedValue({ response: { data: { message: 'ERROR_NOT_OPEN' } } })
    renderPage()
    await screen.findByText('처리 대기')
    fireEvent.change(screen.getByPlaceholderText(/원인 수정 후/), { target: { value: '확인함' } })
    fireEvent.click((screen.getAllByRole('button', { name: '확인 처리' }) as HTMLButtonElement[])[0])
    expect(await screen.findByText('이미 처리된 오류입니다.')).toBeTruthy()
  })
})
