/**
 * 웹 전용 화면(WebView)을 열 때 앱 로그인 세션을 같은 출처의 웹 저장소에 넘긴다.
 * 웹은 localStorage(token/accessToken/auth_token/userRole/userId)로 세션을 읽는다(web/src/shared/api/auth.ts).
 * - 우리 웹 출처(WEB_URL)에서만 쓰고, 다른 출처 문서에서는 아무것도 하지 않는다.
 * - 앱이 로그아웃 상태면 웹에 남은 이전 세션도 지워 다른 계정으로 보이지 않게 한다.
 */
export type WebSession = { token: string; role: string; userId: string }

const TOKEN_KEYS = ['token', 'accessToken', 'auth_token'] as const

export function webOrigin(webUrl: string): string | null {
  try {
    return new URL(webUrl).origin
  } catch {
    return null
  }
}

export function buildWebSessionBootstrap(session: WebSession | null | undefined, webUrl: string): string {
  const origin = webOrigin(webUrl)
  if (!origin) return 'true;'
  const payload = session?.token
    ? { token: session.token, role: session.role ?? '', userId: session.userId ?? '' }
    : null
  return `(function(){try{
if(window.location.origin!==${JSON.stringify(origin)})return;
var s=${JSON.stringify(payload)};var ls=window.localStorage;var keys=${JSON.stringify(TOKEN_KEYS)};
if(s){keys.forEach(function(k){ls.setItem(k,s.token)});ls.setItem('userRole',s.role);ls.setItem('userId',s.userId);}
else{keys.forEach(function(k){ls.removeItem(k)});ls.removeItem('userRole');ls.removeItem('userId');}
}catch(e){}})();true;`
}
