# Phase 1: iOS 푸시(APNs)와 Google / Apple / Facebook 소셜 로그인

기존 Android Expo 푸시(`/api/me/android-push/installations`)와 이메일·비밀번호 로그인은 그대로 둔다.
비밀 값은 저장소에 넣지 않는다.

## Flyway

- `V105__ios_push_delivery.sql` — `ios_push_installations`, `ios_push_deliveries`
- `V106__user_social_accounts.sql` — `users.password_login_enabled`, `user_social_accounts`
- `V110__facebook_social_login.sql` — `FACEBOOK` 공급자 CHECK 확장, 데이터 삭제 요청 기록

기존 마이그레이션 파일은 수정하지 않는다.

## 백엔드 환경 변수 (Railway Development / Production)

### iOS APNs

| 변수 | 설명 |
| --- | --- |
| `APP_IOS_PUSH_ENABLED` | `true`일 때만 iOS 전송 스케줄러가 동작한다. 기본 `false`. |
| `APP_APNS_KEY_ID` | Apple Push Key ID |
| `APP_APNS_TEAM_ID` | Apple Team ID |
| `APP_APNS_BUNDLE_ID` | 기본 `com.globalaudition.app` |
| `APP_APNS_PRIVATE_KEY` | `.p8` 키 본문(PEM). 로그에 남기지 않는다. |
| `APP_APNS_PRODUCTION` | `true`면 production APNs, 아니면 sandbox |
| `APP_IOS_PUSH_POLL_MS` | 전송 폴링 주기. 기본 60000 |

자격 증명이 비어 있으면 설치 등록은 받고, 전송은 성공으로 표시하지 않는다. 구조화 로그 `event=ios_push_skip reason=apns_credentials_missing`.

Android는 기존 `APP_ANDROID_PUSH_ENABLED`, `APP_ANDROID_PUSH_ACCESS_TOKEN`을 유지한다.

### 소셜 로그인

| 변수 | 설명 |
| --- | --- |
| `APP_SOCIAL_GOOGLE_CLIENT_IDS` | 허용 Google OAuth 클라이언트 ID(쉼표 구분). 웹·iOS·Android audience. |
| `APP_SOCIAL_APPLE_CLIENT_IDS` | 허용 Apple audience(쉼표 구분). iOS bundle ID와 웹 Services ID. |
| `APP_SOCIAL_FACEBOOK_APP_ID` | Facebook 앱 ID. 시크릿과 함께 있을 때만 Facebook 로그인이 열린다. |
| `APP_SOCIAL_FACEBOOK_APP_SECRET` | Facebook 앱 시크릿. `debug_token`, `appsecret_proof`, 데이터 삭제 `signed_request` 검증에 쓴다. |
| `APP_SOCIAL_SIGNUP_TICKET_TTL_SECONDS` | 신규 소셜 가입 티켓 TTL. 기본 900 |

클라이언트 ID가 없으면 해당 공급자 검증은 `503 SOCIAL_LOGIN_NOT_CONFIGURED`로 닫힌다.
Facebook 액세스 토큰은 서버가 Graph `debug_token`과 `/me`(`appsecret_proof`)로 검증한다.
Limited Login OIDC ID 토큰은 Facebook JWKS로 검증한다. 이메일이 없으면 기존과 같이 `SOCIAL_EMAIL_REQUIRED`다.
Meta 데이터 삭제 콜백은 `POST /api/auth/social/facebook/data-deletion` 이고, 상태 조회는 `GET /api/auth/social/facebook/data-deletion/{confirmationCode}` 이다.

## 웹 환경 변수

| 변수 | 설명 |
| --- | --- |
| `NEXT_PUBLIC_GOOGLE_CLIENT_ID` | 값이 있을 때만 Google 버튼을 표시 |
| `NEXT_PUBLIC_APPLE_CLIENT_ID` | Apple Services ID. 값이 있을 때만 Apple 버튼을 표시 |
| `NEXT_PUBLIC_FACEBOOK_APP_ID` | Facebook 앱 ID. 값이 있을 때만 Facebook 버튼을 표시 |

## 모바일 환경 변수

| 변수 | 설명 |
| --- | --- |
| `EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID` | Google 웹 클라이언트 ID |
| `EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID` | Google iOS 클라이언트 ID |
| `EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID` | Google Android 클라이언트 ID |
| `EXPO_PUBLIC_FACEBOOK_APP_ID` | Facebook 앱 ID. 값이 있을 때만 Facebook 버튼을 표시 |

값이 없는 공급자 버튼은 숨긴다. Apple 네이티브 로그인은 iOS에서만 표시한다.
번들 ID `com.globalaudition.app`는 변경하지 않는다.

## API

- `PUT/DELETE /api/me/ios-push/installations/{id}`
- `POST /api/auth/social/login` `{ provider, idToken, nonce?, fullName? }`
- `POST /api/auth/social/signup` `{ signupTicket, profile }`
- `POST /api/auth/social/facebook/data-deletion` (`signed_request`)
- `GET /api/auth/social/facebook/data-deletion/{confirmationCode}`

소셜 신규 가입도 기존과 같이 역할, 약관, 지원자 생년월일, 미성년·보호자 정책을 지킨다.
계정 삭제는 연결된 `user_social_accounts`를 지우고, 소셜 전용 계정은 소셜 재인증을 요구한다.
