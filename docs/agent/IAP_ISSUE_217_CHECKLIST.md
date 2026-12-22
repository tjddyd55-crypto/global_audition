# Issue #217 — 구현 대조표 (코드 기준, 2026-12-02)

PR 브랜치 `cursor/iap-issue-217-8d05` 갭 분석·미완료분 구현용. **재개발 없음**, `PaymentOrder`/`CreditService` 재사용.

## A. #216 PARTIAL

| 항목 | 상태 | 근거 |
|------|------|------|
| 지원 화면 → 충전 → 복귀 | **PASS** | `apply.tsx` `returnTo` 파라미터 → `credits/index` → `checkout.tsx` 성공 시 `router.replace(returnPath)` + `payments.returnToApply` 버튼 |
| TEST/LIVE 서버 일치 표시 | **PASS** | `IapPaymentService.orderView.environment`; 모바일 `iapOrderEnvTest`/`iapOrderEnvLive`/`iapLiveCheckout` 8개 언어 (`iapCheckoutCopy.ts`) |

## B. Google Play (2-2)

| 항목 | 상태 | 파일/테스트 |
|------|------|-------------|
| purchaseState 검증 | PASS | `GooglePlayPurchaseVerifier.java` / `IapPaymentFlowIT` |
| quantity = 1 | PASS | `GooglePlayPurchaseVerifier` `GOOGLE_QUANTITY_NOT_ONE` |
| packageName | PASS | `IapGuardProperties`, RTDN/Voided |
| acknowledge+consume | **PASS** | 서버 `GooglePlayPurchaseConsumer` (`:consume`) 크레딧 지급 커밋 후 멱등 호출, `ALREADY_CONSUMED` 안전 처리, 스케줄/관리자 재시도; 클라이언트 `finishTransaction` 
| pending 거래 | PASS | state≠0 거부; 모바일 pending 복구 `iapCheckoutRecovery` |
| Voided Purchases | PASS | `GooglePlayVoidedPurchasesService`, `IapGoogleRtdnService` / `IapRefundAndWebhookIT` |
| Sandbox/Production | PASS | 주문 `environment` + verifier `command.environment()` |
| 계정 바인딩 | PASS | `GooglePlayAccountBindingTest` |

## C. Apple (2-3)

| 항목 | 상태 | 파일/테스트 |
|------|------|-------------|
| bundleId | PASS | `AppleStorePurchaseVerifier`, `app.config.ts` |
| App Store Server API | PASS (configured 시) | `AppleStorePurchaseVerifier` |
| ASSN V2 | PASS | `IapAppleNotificationService` |
| SN environment | PASS | `resolveAppleEnvironment` (Production→LIVE) |
| 미완료 거래 복구 | PASS | `useNativeIap.listUnfinishedPurchases` + `checkout.tsx` resume-verify |
| x5c JWS | PASS | `IapAppleJwsChainValidatorTest` |

## D. 안전성 (2-4)

| 항목 | 상태 | 테스트 |
|------|------|--------|
| 리스너 정리 | PASS | `useNativeIap` per-purchase remove |
| pending 중 중복 결제 차단 | PASS | `busy`/`recoveryOffer` 시 구매 버튼 비활성 |
| 검증 실패 후 재검증 | PASS | `iapPendingOrderStore` + resume-verify |
| SKU/매핑 불일치 | PASS | `IapStoreProductMismatchIT` |
| orphan 환불 차단 | PASS | `IapOrphanRefundBlocksVerifyIT` |
| 미성년 차단 | PASS | `IapMinorPaymentBlockIT` |
| RTDN OIDC | PASS | `IapGoogleRtdnAuthIT` |

## E. 관리자·정산 (2-5, 2-6)

| 항목 | 상태 | 근거 |
|------|------|------|
| 채널 통합 데스크 | PASS | `payments/hub/page.tsx` |
| 스토어 가격 vs 내부 매핑 구분 | PASS | hub·`iap-products` 안내 문구 |
| IAP 정산 팩트 조회 | PASS | `GET /admin/iap/settlement-facts` |
| charge_amount_minor on IAP order | PASS | `IapPaymentService.createOrder` / `IapPaymentFlowIT` |
| 계약 비율 분리 | 코드 수정 | `IapSettlementRecorder` 는 국가 계약 `revenue_share_bps` 를 사용한다. 60/40 고정값은 쓰지 않는다. |
| 무료 POINT 제외 | PASS | `free_point_credits = 0` |

## BLOCKED / NOT TESTED (스토어·실기기)

- Play/App Store LIVE 실결제 E2E, 라이선스 테스터 실기기, `app.iap.live.enabled` 운영 승인 후 Dev LIVE 검증.

## Bugbot

- 본 PR: **미실행** (사용자 지시: 필요 시에만 1회, 에이전트 임의 실행 금지). **의견**: 결제·복귀·정산 UI 변경폭이 커서 merge 직전 Default 1회 **권장**하나 사용자 판단에 따름.