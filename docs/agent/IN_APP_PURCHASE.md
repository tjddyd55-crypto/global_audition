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

## DB (Flyway)

| 버전 | 파일 | 비고 |
|------|------|------|
| V90 | `V90__in_app_purchase.sql` | IAP 테이블·프로바이더 시드 (develop 최신과 중복 없음) |
| V91 | `V91__iap_refund_settlement.sql` | 환불·정산·웹훅 로그 |
| (develop) | V89까지 공통 | PR #212 번역은 Flyway 없음 (V95+는 별도 PR) |

## 서버 환경 변수 (이름만, 값은 Railway secret 등)

Spring `app.iap.*` → 환경 변수는 `APP_IAP_*` (kebab는 `_`).

### IAP 플래그·식별자 (`IapGuardProperties` / `IapEnvironmentGuard`)

| 환경 변수 | Spring 키 | 용도 | Dev | Prod |
|-----------|-----------|------|-----|------|
| `APP_IAP_TEST_ENABLED` | `app.iap.test.enabled` | TEST 환경 IAP 주문 허용 | 권장 true (TEST 검증기·Dev) | **false** 권장 |
| `APP_IAP_LIVE_ENABLED` | `app.iap.live.enabled` | LIVE 스토어 IAP (기본 false) | false | 승인 후에만 true |
| `APP_IAP_GOOGLE_TEST_CHECKOUT_ENABLED` | `app.iap.google.test-checkout.enabled` | 운영에서 Google 라이선스 테스터 결제만 허용 (기본 false). 실구매는 계속 LIVE 플래그가 필요 | false | 테스터 트랙에서만 별도 승인 |
| `APP_IAP_GOOGLE_TEST_CHECKOUT_USER_IDS` | `app.iap.google.test-checkout.user-ids` | 테스트 결제를 열 앱 사용자 UUID 목록. 비어 있으면 플래그가 켜져도 결제 화면이 열리지 않음 | 비움 | 테스터 계정 UUID만 |
| `APP_IAP_TEST_VERIFIER_ENABLED` | `app.iap.test-verifier-enabled` | HMAC TEST-IAP 검증기 | true (CI/Dev) | **false** (fail-closed) |
| `APP_IAP_TEST_SIGNING_SECRET` | `app.iap.test-signing-secret` | TEST 토큰 HMAC 시크릿 | CI/Dev secret | 설정 금지 |
| `APP_IAP_ANDROID_PACKAGE` | `app.iap.android-package-name` | Play 패키지 검증 (`com.globalaudition.app`) | 동일 | 동일 |
| `APP_IAP_APPLE_BUNDLE_ID` | `app.iap.apple-bundle-id` | StoreKit bundleId 검증 | 동일 | 동일 |
| `APP_IAP_VOIDED_POLL_ENABLED` | `app.iap.voided-poll.enabled` | Voided Purchases 스케줄 폴링 | 선택 true | 운영 정책 |
| `APP_IAP_VOIDED_POLL_DELAY_MS` | `app.iap.voided-poll.delay-ms` | 폴링 간격 (기본 300000) | 선택 | 선택 |

### Google Play

| 환경 변수 | 용도 | Dev | Prod |
|-----------|------|-----|------|
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | Android Publisher API 서비스 계정 JSON (전체) | Sandbox/내부 테스트용 계정 | 프로덕션 Play 앱 연동 계정 |
| `GOOGLE_PUBSUB_AUDIENCE` | RTDN Pub/Sub push `Authorization: Bearer` 검증 대상. **비우면** push Bearer 검사 생략 | 비움 또는 Dev audience | **필수** 권장 |
| `APP_IAP_ANDROID_PACKAGE` | RTDN·구매 검증 packageName (위와 동일) | ○ | ○ |

Play Console 측(서버 env 아님): RTDN → Pub/Sub 토픽 구독, push URL `POST /api/payments/webhooks/GOOGLE_PLAY`.

### Apple App Store

| 환경 변수 | 용도 | Dev | Prod |
|-----------|------|-----|------|
| `APPLE_IAP_KEY_ID` | App Store Connect API 키 ID | Sandbox 키 | 프로덕션 키 (분리 권장) |
| `APPLE_IAP_ISSUER_ID` | Issuer ID | ○ | ○ |
| `APPLE_IAP_PRIVATE_KEY` | .p8 PEM (개행 `\n` 이스케이프) | ○ | ○ |
| `APPLE_IAP_SANDBOX` | `true` → StoreKit **Sandbox** API 호스트 | **true** | **false** (LIVE 승인 후) |
| `APP_IAP_APPLE_BUNDLE_ID` | 거래 JWS `bundleId` 검증 | ○ | ○ |

App Store Connect 측(서버 env 아님): **appAppleId**(앱 숫자 ID), Consumable SKU, Server Notifications V2 URL `POST /api/payments/webhooks/APPLE_IAP`. 현재 백엔드 코드는 **appAppleId를 읽지 않음** — 콘솔·TestFlight 설정용.

### 결제·런타임 (IAP와 함께 쓰는 기존 변수)

| 환경 변수 | IAP 관련 용도 | Dev | Prod |
|-----------|---------------|-----|------|
| `RAILWAY_ENVIRONMENT_NAME` | `production` 판정 → TEST-IAP·MOCK 차단 | `development` | `production` |
| `APP_PAYMENT_MOCK_ALLOWED` | MOCK PG (IAP와 별 채널) | Dev true 가능 | false |
| `APP_PAYMENT_MINOR_PAID_PURCHASE_ALLOWED` | 미성년 유료 구매 (IAP `createOrder` 동일 가드) | 정책 기본 false | false |

비밀값은 로그·관리자 UI·Git에 넣지 않는다.

## 스토어 상품 ID 매핑안 (가격·지급량 변경 금지)

**원칙**

1. **슈퍼관리자 → 크레딧 패키지** (`credit_packages`)에 이미 있는 `price`(정수 USD), `credits`, `bonus_credits`, `sort_order`를 그대로 사용한다.
2. 스토어 실제 판매 가격·세금·현지 통화는 **Play/App Store 콘솔**이 권위이며, 서버·관리자 USD는 참고만 한다 (1 USD ≈ 1 유상 CREDIT 정책, V43).
3. 등록 후 **결제 관리 → 인앱 상품 매핑** (`iap_store_products`)에서 내부 `credit_package_id` ↔ 스토어 product ID를 연결한다.
4. 아래 스토어 ID는 **제안 명명**이다. 콘솔에 이미 다른 ID가 있으면 그 ID를 매핑 테이블에 넣고, 제안 ID로 가격·수량을 바꾸지 않는다.

**표준 패키지 (관리자에 `price` = `credits` 이고 bonus=0 인 행이 있을 때)**

| 관리자 기준 (예시) | price USD | 지급 CREDIT | bonus | Google Play product ID (제안) | Apple product ID (제안) |
|--------------------|-----------|-------------|-------|--------------------------------|-------------------------|
| 1 크레딧 패키지 | 1 | 1 | 0 | `ga_credits_001` | `ga_credits_001` |
| 3 크레딧 패키지 | 3 | 3 | 0 | `ga_credits_003` | `ga_credits_003` |
| 5 크레딧 패키지 | 5 | 5 | 0 | `ga_credits_005` | `ga_credits_005` |
| 10 크레딧 패키지 | 10 | 10 | 0 | `ga_credits_010` | `ga_credits_010` |
| 20 크레딧 패키지 | 20 | 20 | 0 | `ga_credits_020` | `ga_credits_020` |
| 50 크레딧 패키지 | 50 | 50 | 0 | `ga_credits_050` | `ga_credits_050` |
| 100 크레딧 패키지 | 100 | 100 | 0 | `ga_credits_100` | `ga_credits_100` |

**보너스 포함 패키지** (`bonus_credits` > 0): 위 ID에 `_b{bonus}` 접미사를 붙이거나, 관리자 `name`을 반영한 ID를 쓰되 **지급 credits+bonus는 관리자 값과 동일**하게 유지한다.

**확인 절차**: `GET /api/credit-packages` 또는 Dev DB → active 패키지 목록 → 위 표에서 없는 금액은 **새 행 추가 금지**, 기존 행만 매핑.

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

- `iap_settlement_facts`: charge/refund/fee/tax/net, 국가 활성 계약 `revenue_share_bps` 기준 본사/국가 몫, applicant/store/settlement country, EXPECTED|CONFIRMED. 계약이 없거나 비율이 비어 있으면 몫을 비워 둔다. TEST 주문은 정산 몫을 기록하지 않는다. 구매 시점의 `contract_version_id`와 `country_share_bps`를 저장하고, 이후 환불은 그 비율로 잔여 순수익을 다시 나눈다.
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

Android/iOS 실기기 테스트와 스토어 제출 체크리스트, 읽기 전용 네이티브 준비 상태와 고위험 후속 항목은 `docs/agent/IAP_MOBILE_STORE_RELEASE_CHECKLIST.md` 에 있다. 이 문서는 서명·EAS 프로필·스토어 계정을 바꾸지 않는다.