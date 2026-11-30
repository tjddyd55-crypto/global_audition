# CURSOR_DEV_REPORT — 정식 출시 준비 (Cursor Cloud Agent)

갱신: 2026-11-30 UTC · 기준 develop `482f71a` (Flyway V85) · P0 PR #184 보존(재약화 없음)

## 요약

| # | 항목 | 판정 | PR | CI (스냅샷) |
| --- | --- | --- | --- | --- |
| 1 | P1 Toss 호환 REVIEW + contract-independent 수정 | PARTIAL | [#186](https://github.com/tjddyd55-crypto/global_audition/pull/186) | backend verify: 1차 FAIL(IT user insert) → 수정 푸시, 재실행 대기 |
| 2 | PayPal DIRECT defer (Production 차단) | PASS (코드) | [#186](https://github.com/tjddyd55-crypto/global_audition/pull/186) | 동일 |
| 3 | P2 Android production config | PASS | [#187](https://github.com/tjddyd55-crypto/global_audition/pull/187) | mobile PASS, web 대기 |
| 4 | P2-B Bilibili feature flag | PASS | [#188](https://github.com/tjddyd55-crypto/global_audition/pull/188) | 대기 |
| 5 | P3 fresh-DB / Flyway CI | PARTIAL | [#189](https://github.com/tjddyd55-crypto/global_audition/pull/189) | 대기 · 전체 V1→latest isolated 리허설은 여전히 Grok 박스/Phase 8 |
| 6 | 크레딧/포인트/정산 분리 검토 | PASS (기존) | — | `CreditSettlementExceptionIT` 등 기존 IT · 신규 버그 수정 없음 |

---

## 1. P1 Toss Payments

### 이미 구현된 것 (develop)
- 결제위젯/checkout: `frontend/web/.../toss-checkout`, `buildTossPaymentRequest` (국내 KRW / 해외 USD / foreignEasyPay PayPal-via-Toss)
- Legacy + Global: `PaymentOrderService.confirmToss` (orderNo·amount·paymentKey, 중복 paymentKey 방지), `TossPaymentsAdapter.confirm`
- 금액/환율: 주문 `chargeAmountMinor` + FX 테이블 (하드코딩 없음)
- P0: MOCK fail-closed 유지

### PR #186에서 추가한 contract-independent 수정
- Toss **v2 웹훅**: `tosspayments-webhook-signature` + `transmission-time` HMAC 검증, payload 파싱, PAID 시 **결제 조회 API**로 orderId/amount/currency/status 재검증
- Confirm 응답: orderId·currency·amount 교차 검증
- **Production에서 TEST Toss/MOCK 등 non-LIVE PAID 주문 크레딧 지급 차단** (`paidCreditGrantAllowed`)

### 문서 대비 갭 (구현/계약 대기 — BLOCKED 또는 사용자 결정)
| 갭 | 판정 | 필요한 것 |
| --- | --- | --- |
| LIVE 결제 실행 | BLOCKED | `liveExecutionAllowed()` 의도적 false — LIVE 승인 후 코드+Railway |
| `TOSS_INTERNATIONAL` / 해외 가맹 심사 | BLOCKED | 토스 계약·MID·variantKey·통화 (관리자 DB 설정, 하드코딩 금지 준수) |
| 웹훅 URL LIVE 등록 | BLOCKED | 운영 도메인 |
| PayPal-via-Toss 위젯 파라미터 운영 검증 | NOT TESTED | LIVE clientKey + 계약 |
| 구 Legacy `PaymentOrderService` vs Global `PaymentService` 이중 경로 | PARTIAL | 회귀는 IT로 일부 커버; 운영 전 단일화 검토 권장 |
| HMAC 레거시 `X-Payment-Signature` (MOCK) | PASS | Toss는 v2 헤더 우선 |

---

## 2. PayPal DIRECT (DEFERRED)

| 항목 | 상태 |
| --- | --- |
| `PayPalAdapter` 코드 | 유지 (Sandbox only) |
| Production 사용자 결제수단 노출 | **차단** (`payPalUserFacingAllowed`) — PR #186 |
| 키/계정 | 없음 (의도) |
| P1 완성 (capture ID, webhook, LIVE) | DEFERRED — Sandbox 자격·비즈니스 계정 |

---

## 3. P2 Android

PR #187:
- `EXPO_PUBLIC_*` / EAS production env로 API·Web origin
- `GOOGLE_SERVICES_JSON` → preview·production만 (Dev FCM 파일 prod 누수 방지)
- App Links: `EXPO_PUBLIC_APP_LINK_HOST`, `EXPO_PUBLIC_APP_LINK_AUTO_VERIFY`
- `assetlinks.json`: `ANDROID_APP_LINK_SHA256_FINGERPRINTS` (prod SHA **placeholder/미설정 시 404** — Play Console SHA 필요)

AAB/OTA 발행: 수행 안 함 (요구 준수).

---

## 4. P2-B Bilibili

PR #188:
- `APP_VIDEO_BILIBILI_ENABLED` / `VideoProviderPolicy` — production 기본 OFF
- 검증 API·저장: `VIDEO_PROVIDER_DISABLED`
- `GET /api/public/config` → `videoBilibiliEnabled`
- 공개 조회: `playable=false` when disabled (기본 숨김 UX)

기존 Bilibili URL **삭제 안 함**. Dev 기본 ON.

---

## 5. P3 fresh DB / Flyway

| 항목 | 상태 |
| --- | --- |
| V84/V85 시드 관리자·부트스트랩 | PASS (P0, `SuperAdminProductionBootstrapIT`) |
| `country_minor_policies` Dev 기본값 메모 | PASS (V71 + PR #189 IT) |
| `SPRING_FLYWAY_REPAIR_ON_MIGRATE` | PR #189 — env로 Production에서 false 권장 |
| 빈 DB V1→V85 전체 리허설 CI 단일 job | PARTIAL — PG 컨테이너 full flyway 리허설 미구축; assertion IT로 운영 전제 고정 |
| Prod Flyway auto-repair | PARTIAL — 설정만 env화, Railway Prod 값은 사용자 Phase 8 |

---

## 6. 크레딧 / 포인트 / 정산

**검토 결과 PASS (신규 수정 없음)**

- **지급**: `CreditService.applyChargeFromPaymentOrder` — orderNo 기준 CHARGE dedup (PR #186에서 production non-LIVE 차단 추가)
- **paid vs free**: `CreditAllocation` FREE/PAID 버킷, `JdbcCreditLotStore` 정산 시 `ledger_environment IN ('MOCK','TEST')` 제외
- **정산**: `CreditSettlementExceptionIT` — MOCK/TEST 제외, PAID 사용만, 환불·중복 reconcile
- **환불/취소**: `refundLinkedCredits`, attribution refund 경로 기존 IT
- **재시도 이중 차감**: apply 멱등·원장 EXISTS 패턴

잔여 **NOT TESTED**: LIVE Toss/PayPal 실제 PG와 ledger_environment LIVE 라벨링 end-to-end.

---

## PR · CI

| PR | 브랜치 | 비고 |
| --- | --- | --- |
| [#186](https://github.com/tjddyd55-crypto/global_audition/pull/186) | `cursor/payment-guards-toss-8166` | backend-tests verify — user insert 수정 후 재실행 |
| [#187](https://github.com/tjddyd55-crypto/global_audition/pull/187) | `cursor/android-prod-config-8166` | mobile green |
| [#188](https://github.com/tjddyd55-crypto/global_audition/pull/188) | `cursor/bilibili-feature-flag-8166` | |
| [#189](https://github.com/tjddyd55-crypto/global_audition/pull/189) | `cursor/fresh-db-ci-p3-8166` | develop 기준(payPal assertion은 #186 병합 후 확장 가능) |

로컬 VM: Postgres 미기동으로 IT 일부 미실행. CI `backend-tests` / `frontend-checks`가 최종 판정.

---

## 사용자 / 계약 결정 필요

1. 토스 가맹·MID·TEST/LIVE 키·해외 심사·웹훅 URL (§PRODUCTION_READINESS 7)
2. Play App Signing SHA-256 → `ANDROID_APP_LINK_SHA256_FINGERPRINTS`
3. Prod Firebase / `GOOGLE_SERVICES_JSON` (production EAS)
4. PayPal 비즈니스·Sandbox (P1 재개 시)
5. Production `SPRING_FLYWAY_REPAIR_ON_MIGRATE=false`, `APP_VIDEO_BILIBILI_ENABLED=false` Railway 설정

---

## P0 회귀

PR #184 동작 변경 없음(추가 가드만). MOCK·시드 관리자·부트스트랩 IT 유지.