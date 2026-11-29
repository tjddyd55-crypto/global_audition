# CODEX_HANDOFF — Codex 재개 지시 (정식 출시 준비)

작성: Grok Bot, 2026-11-29 KST. 기준 develop `6b7994e7f08c67e408f807f7c3fee0128f4a24be`, main `a714ba9a…`, Flyway 최신 V83.
Codex 작업 폴더: `C:\Users\tjddy\Documents\ChatGPT\오디션 플랫폼\global_audition` (develop, 미커밋 0건). 새 클론을 만들지 말고 여기서 `git fetch && git switch -c <branch> origin/develop`.
배경 자료: `docs/agent/RELEASE_PROGRESS.md`, `docs/agent/PRODUCTION_READINESS.md`.

## 공통 규칙 (금지 범위)
- main 병합, Production 배포, Production DB에 스키마 적용·데이터 쓰기, Prod/Dev R2 변경, LIVE 결제·LIVE 키 등록, 정산 지급, production OTA, Play 출시, S25 조작, 신규 유료 서비스: **금지**.
- 기존 Flyway(V1~V83) 수정 금지. 필요 시 V84부터 신규 추가하고 PR에 이유·영향 기록.
- 비밀값을 코드·로그·PR·보고서에 남기지 않는다. 가격·지원비·포인트량·정산율·국가 계약 등 정책값을 임의 확정하지 않는다.
- 이미 완료된 기능(다단계 심사, 공개 투표, 포인트, 8개 언어, 푸시, App Links, Bilibili 등) 재개발 금지. 출시 차단 수정만.
- 작업 단위마다 PR → CI(backend-tests, frontend-checks) 통과 → develop 병합 → Railway Dev 자동배포 확인. 결과(PR 번호·파일·테스트 수·Flyway 버전)를 `RELEASE_PROGRESS.md`에 추가.

## P0 (먼저, 작고 출시 차단) — 운영 안전장치
1. **MOCK 결제 Production 차단**: `backend/src/main/java/com/audition/platform/application/payment/PaymentEnvironmentGuard.java`의 `mockAllowed()`가 Spring 프로필만 본다. Railway Prod는 프로필이 없어 MOCK 허용됨. `RAILWAY_ENVIRONMENT_NAME/RAILWAY_ENVIRONMENT=production` 또는 명시적 `APP_PAYMENT_MOCK_ALLOWED`(기본 false, Dev에서만 true)로 판단하도록 수정. 기본값은 안전 쪽(차단). `PaymentEnvironmentGuardTest` 확장.
2. **V17 기본 SUPER_ADMIN**: 신규 설치 시 `superadmin@audition.local`이 공개된 초기 비밀번호로 ACTIVE 생성된다. V17은 수정하지 말고, (a) 신규 마이그레이션으로 Production에서 이 계정을 비활성/잠금 처리하거나 (b) `infra/SuperAdminBootstrapRunner.java`를 Production에서도 env(`BOOTSTRAP_SUPER_ADMIN_EMAIL/PASSWORD`)로 1회 생성·회전 가능하게 하고 V17 계정을 비활성화. Dev 기존 관리자 로그인은 유지. 방식 선택 근거를 PR에 기록.

## P1 — PayPal 운영 결제 보완
대상: `application/payment/gateway/PayPalAdapter.java`, `GatewayTypes.java`, `PaymentGateway.java`, `PaymentService.java`, `api/GlobalPaymentController.java`(`POST /webhooks/{providerId}`), `PaymentEnvironmentGuard.java`, 결제 주문/원장/환불/정산 관련 서비스, 웹 `frontend/web/src/app/[locale]/credits/*`(PayPal 페이지 없음).
- 환경 분리: provider environment TEST→`https://api-m.sandbox.paypal.com`, LIVE→`https://api-m.paypal.com`. LIVE 실행은 `liveExecutionAllowed()` 정책 그대로 차단 유지(설정만 준비).
- 서버 주문 생성: `POST /v2/checkout/orders`(intent CAPTURE, amount=서버 주문 금액, `custom_id`/`reference_id`=orderNo, `PayPal-Request-Id` 멱등키). 웹 결제 페이지(PayPal JS SDK 버튼 또는 approve 링크) 추가.
- capture: `POST /v2/checkout/orders/{id}/capture` 후 금액·통화·custom_id를 주문과 대조, **capture ID 저장**(필요 시 V84 컬럼), 중복 승인 방지.
- 환불: `POST /v2/payments/captures/{capture_id}/refund` 전액/정책상 부분환불, 상태 조회, 크레딧 회수·원장·국가 정산 조정.
- 웹훅: `POST /v1/notifications/verify-webhook-signature`(헤더 PAYPAL-TRANSMISSION-ID/TIME/SIG, PAYPAL-CERT-URL, PAYPAL-AUTH-ALGO + webhook_id + 원문 이벤트) → `SUCCESS`만 처리. 이벤트 ID 중복 방지. 처리 이벤트: PAYMENT.CAPTURE.COMPLETED/DENIED/REFUNDED/REVERSED.
- 실패/취소/재시도, 관리자 오류 조회. Toss·크레딧 원장 정책 훼손 금지.
- 테스트: `PayPalAdapterTest`, `GlobalPaymentFlowIT`, `PaymentStabilizationIT` 확장(MockWebServer 등 내부 MOCK). 실제 Sandbox 연동은 사용자 Sandbox 자격 확보 후 Grok Bot이 Dev에서 검증 — 내부 MOCK과 구분해 보고.

## P2 — Android 운영 설정
대상: `frontend/mobile/app.config.ts`, `frontend/mobile/eas.json`, `frontend/web/src/app/.well-known/assetlinks.json/route.ts`, 푸시 관련 `frontend/mobile/src/**`.
- production 프로필에서 API/Web URL, allowed hosts를 env로 주입(현재 `frontend-production-8613a.up.railway.app` 하드코딩 → 운영 도메인 확정 시 교체 가능하게).
- `googleServicesFile`을 production에서도 env(`GOOGLE_SERVICES_JSON`, EAS file secret)로 받게. 값 미확보 시 빌드는 푸시 비활성으로 안전하게.
- App Links intent filter를 프로필별 호스트로(운영 호스트 미확정이면 production은 autoVerify 비활성 유지). assetlinks.json은 env로 운영 SHA-256 목록 제공.
- version/versionCode: `appVersionSource: remote` 유지, 운영 버전·runtimeVersion 정책 문서화(Play 실제 versionCode는 사용자 확인 후).
- 테스트: `cd frontend/mobile && npx tsc --noEmit && npx jest --ci`. 빌드·OTA 발행은 하지 않음.

## P3 — Production 신규 DB 시드 검증
- 리허설 결과(Grok Bot, 로컬 PG17): V1→V83 성공, validate·멱등 PASS, 데모 데이터 0. 남은 것: P0의 두 FAIL 해결 후 재검증 IT 추가.
- 신규 통합 테스트: 빈 DB에 전체 Flyway 적용 후 (1) SUPER_ADMIN 기본계정 비활성/부재, (2) MOCK provider/methods 비활성(Production 설정 시), (3) auditions/QA 계정 0, (4) V43 제약 만족, (5) 재실행 무변경 확인.
- `application.yml`의 `spring.flyway.repair-on-migrate: true`가 Production에 적절한지 검토(실패 이력 자동 repair 위험).

## P4 — 운영 서버 설정 코드
- `APP_CORS_ALLOWED_ORIGINS`, `app.public-base-url`, Next `BACKEND_PROXY_ORIGIN`(사설 `http://backend.railway.internal:8080` 사용 가능 여부) 정리.
- Railway healthcheck 경로(`/api/health`) 문서화, Prod 시작 명령/메모리.
- 레거시 env(`AWS_*`, `APP_ALLOW_LEGACY_CREDIT_CHARGE`) 사용처 확인 및 정리 계획. `docs/RAILWAY_ENV_VARS.md` 갱신(이름만).
- 실제 Railway 변수 변경은 하지 말고 필요한 변경 목록을 PR 본문에 기록.

## P5 — 최종 자동 테스트 / 출시 후보
- Backend: `cd backend && JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n=')" mvn -B verify` (직전 기준 unit 362 + IT 134 PASS, S3 IT 1 skip).
- Web: `cd frontend/web && npm ci && npm run lint && npx tsc --noEmit && npx jest --ci && npm run build` (직전 224 PASS).
- Mobile: `cd frontend/mobile && npm ci --legacy-peer-deps && npx tsc --noEmit && npx jest --ci` (직전 109 PASS).
- 후보 SHA·CI URL·Flyway 최종 버전을 `RELEASE_PROGRESS.md`에 기록. main 병합은 하지 않음.

## 완료 보고 형식
PR 번호/URL, 변경 파일, 신규 Flyway, 각 CI 결과·테스트 수, develop 병합 커밋, Railway Dev 배포 ID, 남은 차단, 사용자 승인 필요 사항. 상태 라벨은 PASS/PARTIAL/FAIL/BLOCKED/NOT TESTED.
