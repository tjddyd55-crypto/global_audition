# 인앱 결제 (Google Play / Apple IAP)

## SDK 선정

| 후보 | 결정 |
|------|------|
| **expo-iap** (선정) | Expo SDK 54 / RN 0.81 / Kotlin 2.x와 호환. Google Play Billing 8.x·StoreKit 2 경로. OTA 불가 네이티브 모듈 → EAS 네이티브 빌드 필수. |
| react-native-iap | 동일 영역이나 Expo config plugin·유지보수 측에서 expo-iap가 Expo 54 기준 공식 경로에 가깝다. |
| RevenueCat 등 SaaS | **금지** (지시). 서버 직접 검증. |

React Compiler: Expo 54에서 expo-iap 동작 보고 있음. 문제 시 `unstable_reactCompilerExclude`에 `node_modules/expo-iap/**` 검토.

## 아키텍처

```
Mobile (expo-iap) → POST /api/iap/orders → payment_orders (READY)
                  → 스토어 결제
                  → POST /api/iap/verify → Google/Apple API (+ TEST 서명 검증기)
                  → payment_orders (PAID) + iap_store_receipts + CreditService.applyChargeFromPaymentOrder
                  → 클라이언트 consume/finish → POST /api/iap/consume-ack
```

- 기존 `PaymentOrder` / `CreditService` / 크레딧 원장·lot 정책 재사용.
- 채널 코드: `GOOGLE_PLAY`, `APPLE_IAP` (`payment_provider_configs` V90 시드).
- 상품 매핑: `iap_store_products` (내부 package ↔ 스토어 product ID).
- 멱등성: `iap_store_receipts (channel, store_transaction_id)` 유니크, purchase token 유니크.

## DB

- **V90__in_app_purchase.sql** — 신규 전용. 기존 Flyway 변경 없음.

## 환경 변수 (값은 Railway secret 등에만 저장)

| 변수 | 용도 |
|------|------|
| `APP_IAP_TEST_ENABLED` | Dev TEST IAP 주문 허용 (기본 true, production 에서는 false 권장) |
| `APP_IAP_LIVE_ENABLED` | LIVE IAP (기본 **false**, 승인 없이 LIVE 불가) |
| `APP_IAP_TEST_VERIFIER_ENABLED` | CI/Dev 전용 HMAC 테스트 검증기 |
| `APP_IAP_TEST_SIGNING_SECRET` | 테스트 토큰 서명 |
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | Play Developer API (Android Publisher) |
| `APPLE_IAP_KEY_ID` | App Store Connect API 키 |
| `APPLE_IAP_ISSUER_ID` | Issuer ID |
| `APPLE_IAP_PRIVATE_KEY` | .p8 PEM (한 줄 이스케이프) |
| `APPLE_IAP_SANDBOX` | Sandbox API 사용 여부 (기본 true) |
| `APP_IAP_ANDROID_PACKAGE` | 기본 `com.globalaudition.app` |
| `APP_IAP_APPLE_BUNDLE_ID` | 기본 `com.globalaudition.app` |

## 관리자

- 메뉴: **결제 관리 → 인앱 상품 매핑** (`/admin/super/payments/iap-products`)
- API: `GET/PUT /api/admin/iap/products`, `GET /api/admin/iap/connection`
- `GOOGLE_PLAY` / `APPLE_IAP` 공급자 ON/OFF는 기존 **결제 공급자** 화면에서 `payment_provider_configs.enabled`.

## 스토어 등록 (BLOCKED 항목 — 계정 접근 없음)

| 플랫폼 | 준비 절차 (코드/문서만) | 상태 |
|--------|-------------------------|------|
| Play Console | Package `com.globalaudition.app`, consumable 등록, RTDN Pub/Sub, 라이선스 테스터, AAB | **BLOCKED** (콘솔 접근 없음) |
| App Store Connect | Bundle ID, consumable, Server API 키, SN V2, Sandbox 계정, TestFlight | **BLOCKED** |

## 네이티브 빌드

- `expo-iap` 플러그인 추가 → **appVersion** `runtimeVersion` 정책에 따라 메이저/마이너 버전 bump 필요.
- Dev: `eas build --profile preview` 후 실기기 Sandbox.

## 테스트

- **단위**: `IapTestPurchaseVerifierTest` (서명 검증)
- **통합**: `IapPaymentFlowIT`, `IapRefundAndWebhookIT`, `IapSecurityIT`, `IapMinorPaymentBlockIT` (Postgres + TEST 검증기)
- **Apple x5c**: `IapAppleJwsChainValidatorTest`
- **실기기 Sandbox**: Galaxy S25 / iOS **NOT TESTED** — 스토어 계정·상품 없음

## Bugbot

- 결제·회계 변경 완료 후 필요 시 Default 1회 수동 검토 (본 PR merge 전 팀 정책에 따름). **이번 에이전트 실행에서 Bugbot 미실행.**

## 환불·웹훅 (V91)

- `POST /api/payments/webhooks/GOOGLE_PLAY` — RTDN Pub/Sub push (선택 `GOOGLE_PUBSUB_AUDIENCE`)
- `POST /api/payments/webhooks/APPLE_IAP` — Server Notifications V2 (`signedPayload` JWS)
- Voided Purchases 폴링: `app.iap.voided-poll.enabled=true`
- 환불 멱등: `iap_refund_events.idempotency_key`
- 크레딧 회수: 토스/PayPal과 동일 — `issued - refundedCredits` 후 `CreditService.refundLinkedCredits` (잔액 부족 시 `CONFLICT` → `credits_unrecoverable` + 정산 기록만)
- 전량 사용 후 환불: `credits_unrecoverable` 기록 + 정산 EXPECTED (신규 차감/제재 정책 없음)

## 정산 스냅샷

- `iap_settlement_facts`: charge/refund/fee/tax/net, 60/40 split, applicant/store/settlement country, EXPECTED|CONFIRMED
- `revenue_attributions` REFUND: cash link 존재 시 `IapAttributionBridge` 자동 기록

## 관리자

- `/admin/super/payments/iap-ops` — 대시보드, 미처리 consume, 재검증, 환불 목록
- API: `/api/admin/iap/dashboard|refunds|pending-consumes|orders/{orderNo}/reverify`

## TEST-IAP 가드

- Production / LIVE 주문 / `app.iap.live.enabled` 에서 TEST verifier **항상 거부** (`ProductionIapTestVerifierBlockIT`)

## Apple JWS (프로덕션)

- 공개 신뢰 앵커: `backend/src/main/resources/certs/apple-root-ca-g3.pem` (Apple Root CA - G3)
- `IapAppleJwsChainValidator`: `x5c` PKIX, OID leaf `1.2.840.113635.100.6.11.1` / intermediate `1.2.840.113635.100.6.2.1`, 만료 검사, ES256 서명
- SN V2 · `signedTransactionInfo` · App Store API 응답 JWS 모두 `IapAppleJwsVerifier` 경유 (TEST-JWS는 dev/CI 전용)
- 단위: `IapAppleJwsChainValidatorTest` (자체 CA 정상/위조/만료)

## credit lot 참고

- 충전 시 lot 행은 즉시 생성되지 않음. `JdbcCreditLotStore.rebuild()`가 `payment_orders` PAID·원장을 재생산 (토스/PayPal 동일).
- IAP 환불 회수량은 lot이 아니라 **주문의 `creditsIssued` / `refundedCredits`** 기준 (PaymentService.refund와 동일).

## 남은 BLOCKED

1. Play/App Store 콘솔 SKU·유료 계약·실기기 Sandbox E2E
2. LIVE IAP 활성화·스토어 유료 계약 (별도 승인)