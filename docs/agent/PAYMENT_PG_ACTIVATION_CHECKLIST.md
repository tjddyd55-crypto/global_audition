# 토스 / PayPal 승인 후 활성화 체크리스트

Issue #219. 기본값은 모두 **LIVE 차단(fail-closed)**. 비밀값은 Railway·관리자 화면에만 입력하고 저장소·PR·채팅에 넣지 않는다.

## 공통

| 항목 | 환경 변수 / 설정 | 비고 |
| --- | --- | --- |
| 실행 환경 이름 | `RAILWAY_ENVIRONMENT_NAME` | production 이면 MOCK·sandbox 정책 강화 |
| 미성년 유료 구매 | `APP_PAYMENT_MINOR_PAID_PURCHASE_ALLOWED` | 기본 `false` 유지 |

## 토스페이먼츠

| 항목 | 환경 변수 / 설정 | Dev | Prod |
| --- | --- | --- | --- |
| LIVE 실행 플래그 | `APP_PAYMENT_TOSS_LIVE_ENABLED` → `app.payment.toss.live.enabled` | 승인 전 `false` | 승인 후에만 `true` |
| TEST 시크릿 | `TOSS_TEST_SECRET_KEY` 또는 관리자 **결제 설정** TEST 시크릿 | 필요 | TEST 키만 |
| LIVE 시크릿 | `TOSS_LIVE_SECRET_KEY` 또는 관리자 LIVE 시크릿 | 비움 | 심사·계약 후 |
| 클라이언트·MID·variant | `TOSS_TEST_CLIENT_KEY`, `TOSS_VARIANT_KEY`, `TOSS_MID` 또는 관리자 UI | TEST | LIVE 일치 쌍 |
| 슈퍼관리자 채널 | 관리자 **결제 설정**: `enabled=true`, `environment=LIVE`, 키·MID·variantKey 완비 | OFF | LIVE 전부 충족 시만 |
| 웹훅 URL (토스 콘솔) | `https://<웹 호스트>/api/payments/webhooks/TOSS_DOMESTIC` (가맹 ID에 맞게 조정) | Dev 호스트 | 운영 호스트 |
| 웹훅 시크릿 | 가맹점 웹훅 시크릿 → 관리자 **공급자 시크릿** 또는 플랫폼 설정 | TEST | LIVE |

Prod에서 LIVE 실행 조건: `APP_PAYMENT_TOSS_LIVE_ENABLED=true` **그리고** 슈퍼관리자 결제 채널이 LIVE로 완전 활성화되어 있을 것.

## PayPal (직접 연동 — 코드 유지, 기본 비활성)

| 항목 | 환경 변수 / 설정 | Dev | Prod |
| --- | --- | --- | --- |
| LIVE 실행 플래그 | `APP_PAYMENT_PAYPAL_LIVE_ENABLED` → `app.payment.paypal.live.enabled` | `false` 기본 | 승인 후에만 `true` |
| API 모드 | `APP_PAYMENT_PAYPAL_MODE` = `sandbox` \| `live` | `sandbox` | **`live`** (sandbox 금지) |
| API base (선택) | `APP_PAYMENT_PAYPAL_API_BASE` | 비우면 mode로 결정 | `https://api-m.paypal.com` |
| 클라이언트·시크릿 | 관리자 **PAYPAL** 공급자 시크릿 `client_id` / 시크릿 | Sandbox 앱 | Live 앱 |
| 웹훅 ID | `PAYPAL_WEBHOOK_ID` 또는 시크릿 행 `merchant_id` | Sandbox 웹훅 ID | Live 웹훅 ID |
| 웹훅 URL (PayPal 개발자) | `https://<웹 호스트>/api/payments/webhooks/PAYPAL` | Dev | 운영 |
| 웹훅 검증 | 로컬 HMAC 사용 안 함 — 서버 `verify-webhook-signature` API | 동일 | 실패 시 400 (fail-closed) |

Prod에서 `sandbox` API가 설정되면 기동 시 차단 로그가 남고 PayPal 주문·capture·환불이 거부된다.

## iOS Universal Links

| 항목 | 웹 (Next) | 모바일 (EAS) |
| --- | --- | --- |
| AASA | `APPLE_APP_LINK_TEAM_ID`, `IOS_APP_LINK_HOSTS`, `IOS_APP_BUNDLE_ID` | — |
| 경로 | `/.well-known/apple-app-site-association` (Team ID 미설정 시 404) | — |
| associatedDomains | — | `IOS_ASSOCIATED_DOMAINS` (예: `applinks:example.com`) 또는 preview/prod 호스트 env |

## Android App Links (참고)

`ANDROID_APP_LINK_HOSTS`, `ANDROID_APP_LINK_SHA256_FINGERPRINTS` — `/.well-known/assetlinks.json`