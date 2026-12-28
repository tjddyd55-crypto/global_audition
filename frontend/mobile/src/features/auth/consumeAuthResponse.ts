/**
 * AuthSession 성공 응답은 부모 리렌더로 `onToken` 이 바뀌어도 한 번만 소비한다.
 * 같은 응답 객체를 다시 제출하면 로그인 API 가 반복 호출된다.
 */
export function takeFreshAuthResponse<T>(consumed: { current: T | null }, response: T | null | undefined): T | null {
  if (response == null || consumed.current === response) {
    return null
  }
  consumed.current = response
  return response
}
