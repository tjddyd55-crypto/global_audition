# CODEX_HANDOFF — Codex 재개 지시 (정식 출시 준비)

갱신: 2026-11-29 KST (Grok Bot). 기준 develop `6b7994e7f08c67e408f807f7c3fee0128f4a24be`(이 문서 PR #181 병합 후 develop HEAD로 갱신), main `a714ba9a…`, Flyway 최신 V83 → 신규는 **V84부터**.
Codex 작업 폴더: `C:\Users\tjddy\Documents\ChatGPT\오디션 플랫폼\global_audition` (develop, 미커밋 0건). 새 클론 금지, `reset --hard`/`clean` 금지. `git fetch && git switch -c <branch> origin/develop`.
Codex 사용량: 제한 중, 재설정 시각 미확인(추측하지 않음). 자동 재개 기능 없음 → 사용자가 `/workspace/검증결과/codex-resume-prompt.md`(Grok 박스) 내용을 Codex에 붙여 넣어 재개.

## 공통 금지
main 병합(= Production 배포, 아래 "main 자동 배포" 참고) · Production 배포/DB 쓰기 · R2 변경 · LIVE 결제/키 · 정산 지급 · production OTA · Play 출시 · S25 · 유료 서비스 · 기존 Flyway(V1~V83) 수정 · 정책값(가격·지원비·포인트량·정산율·연령) 확정 · 비밀값 출력/커밋 · 완료 기능 재개발.
작업 단위: 브랜치 → PR → CI(backend-tests, frontend-checks) → develop 병합 → Railway Dev SUCCESS 확인 → `docs/agent/RELEASE_PROGRESS.md`에 결과 추가.

---

## P0-A. 기본 슈퍼 관리자 보안 (FAIL → 수정)

### 재현 (Grok Bot, 로컬 PG17 + develop jar, 2026-11-29)
1. 빈 DB에 앱 기동(`RAILWAY_ENVIRONMENT(_NAME)=production`, 프로필 없음) → Flyway V1~V83 적용.
2. `select email, role, account_status from users` → `superadmin@audition.local | SUPER_ADMIN | ACTIVE` 1행.
3. V17 파일 4번째 줄 주석에 초기 비밀번호가 평문으로 있다(공개 저장소). → 누구나 Production 관리자 로그인 가능(로그인 API `AuthService` L160은 ACTIVE만 확인).
4. `SuperAdminBootstrapRunner`는 `RAILWAY_ENVIRONMENT_NAME=development`일 때만 동작 → Production에서는 교체/생성 수단 없음.
5. 참고: Dev의 `BOOTSTRAP_SUPER_ADMIN_EMAIL`은 `superadmin@audition.local`이 **아님**(해시 비교로 확인) → V17 계정 비활성화가 Dev 관리자 로그인에 영향 없음.
6. `JwtAuthFilter`는 요청마다 `account_status='ACTIVE'`와 `bootstrap_credential_version` 일치를 확인 → 계정을 SUSPENDED로 바꾸면 기존 토큰도 즉시 무효.

### 수정 설계
1. **신규 `V84__disable_seed_super_admin.sql`** (모든 환경, 멱등):
   ```sql
   UPDATE users
      SET account_status = 'SUSPENDED',
          role = CASE WHEN role IN ('SUPER_ADMIN','GLOBAL_SUPER_ADMIN') THEN 'APPLICANT' ELSE role END,
          password_hash = '!disabled-seed-account',   -- BCrypt 형식이 아니므로 어떤 비밀번호와도 불일치
          recovery_code_hash = NULL, recovery_code_lookup = NULL, recovery_code_issued_at = NULL,
          bootstrap_credential_version = NULL,
          updated_at = NOW()
    WHERE lower(email) = 'superadmin@audition.local'
      AND bootstrap_credential_version IS NULL;      -- 부트스트랩이 관리하는 계정은 건드리지 않음
   ```
   - **Grok Bot 사전 검증(2026-11-29 KST, 박스 일회용 PG17):** V1→V83 SQL 적용 후 위 UPDATE 실행 → `APPLICANT / SUSPENDED / password_hash='!disabled-seed-account' / recovery NULL`. 2회 실행해도 오류 없음(상태 동일, updated_at만 갱신 → 원하면 `AND account_status <> 'SUSPENDED'` 조건 추가). 컬럼명 모두 실제 스키마와 일치(users.updated_at=V2, recovery_*=V38, bootstrap_credential_version=V80, role CHECK=V49에 APPLICANT 포함). seed 계정 id를 참조하는 다른 테이블 행 0건.
   - `password_hash` NOT NULL 여부·`PasswordEncoder.matches`가 비정상 해시에서 예외 없이 false인지 테스트로 확인(예외면 로그인 실패 처리 확인). 컬럼명은 실제 스키마로 맞출 것.
   - V17은 수정하지 않는다(신규 설치에서도 V17 생성 → V84 즉시 비활성).
2. **`SuperAdminBootstrapRunner` Production 모드 추가** (Dev 모드 동작은 그대로 유지):
   - 실행 조건: `RAILWAY_ENVIRONMENT_NAME`이 `production`이고 `BOOTSTRAP_SUPER_ADMIN_EMAIL` + `BOOTSTRAP_SUPER_ADMIN_PASSWORD`(Railway 비밀 변수)가 있을 때.
   - **create-if-absent**: `pg_advisory_xact_lock` 후, 부트스트랩 관리 계정(`bootstrap_credential_version IS NOT NULL`)이 없을 때만 생성. 이미 있으면 **아무것도 바꾸지 않는다**(재시작해도 비밀번호 초기화 없음).
   - 회전은 명시적 의사표시가 있을 때만: 예) `BOOTSTRAP_SUPER_ADMIN_ROTATION_ID`(사용자 임의 문자열) 값이 DB에 저장된 마지막 회전 ID와 다를 때만 비밀번호 교체 + `bootstrap_credential_version` 갱신(→ 기존 세션 무효). 회전 ID는 해시로 저장(신규 컬럼은 V85 등 신규 마이그레이션).
   - Production에서는 **다른 관리자 권한 회수/삭제 금지**(`revokeOtherSuperAdmins`는 Dev 모드 전용).
   - 비밀번호 정책: Production은 최소 12자 이상 + 공개된 V17 비밀번호/이메일과 같으면 거부. 로그에는 결과 코드만(이메일·비밀번호 출력 금지).
   - 대상 이메일이 이미 일반 회원으로 존재하면 자동 승격하지 말고 경고 후 중단(계정 탈취 방지).
3. **운영 공개 전 차단(fail-closed)**: Production에서 활성 SUPER_ADMIN이 0명이면 공개 엔드포인트 대신 관리자 초기화 필요 상태를 노출하거나(예: `/api/health`에 `adminReady=false` + 운영 체크리스트), 최소한 기동 로그 ERROR와 함께 Railway healthcheck가 실패하도록 선택. 방식은 PR에 근거 기록.
4. `.env.example`/`docs/RAILWAY_ENV_VARS.md`에 변수 **이름만** 추가. 실제 값은 사용자가 Railway Prod Backend 변수에 직접 입력.

## P0-B. Production MOCK 결제 차단 (FAIL → 수정)

### 재현
1. 신규 설치 시 V57이 `payment_provider_configs.MOCK`을 `enabled=t, contract=TEST_READY, connection=CONNECTED`로, `payment_country_methods`에 KR/PH/JP/US MOCK_CARD를 `enabled=t`로 생성.
2. `PaymentEnvironmentGuard.mockAllowed()`는 Spring 활성 프로필 `prod/production`일 때만 false. Railway는 프로필을 쓰지 않음(`application-production.yml`은 "사용 중지") → Production에서 **true**.
3. 따라서 `/api/payments/methods`가 MOCK을 노출하고(`PaymentMethodGate` L33), `/api/payments/orders` → `/orders/{no}/confirm`(MockPaymentAdapter `SUCCESS`→PAID) 또는 `/api/payments/webhooks/MOCK`, `/api/payments/callback/success`, 관리자 MOCK 테스트(`PaymentService` L561~)로 무료 크레딧 지급 가능.
4. **추가 우회 경로(정적 분석)**: 관리자 `PATCH /api/admin/payment-providers/MOCK`은 environment를 `TEST`로 바꿀 수 있다(LIVE만 거부, L358). 이후 `PaymentService` L301/L663·`PaymentMethodGate`는 `environment=="MOCK"`만 검사하므로 가드를 건너뛰고, `registry.require("MOCK")`은 MockPaymentAdapter를 그대로 반환 → mockAllowed가 false여도 MOCK 결제 성립.

### 수정 설계 (Backend 단계에서 실제 차단)
1. **`PaymentEnvironmentGuard` fail-closed 재작성**:
   - `mockAllowed()` = (`APP_PAYMENT_MOCK_ALLOWED` == `true`) **AND** (`RAILWAY_ENVIRONMENT_NAME` ∈ 허용 목록 `APP_PAYMENT_MOCK_ENVIRONMENTS`, 기본 `development,test,local`) **AND NOT** (`RAILWAY_ENVIRONMENT_NAME`/`RAILWAY_ENVIRONMENT`가 `production` 또는 Spring 프로필 `prod/production`).
   - Railway 변수가 없고 로컬/테스트일 때: `spring.profiles.active`에 `test` 또는 `local`이 있을 때만 허용(테스트 슬라이스는 프로필로 명시). 그 외 불명확 → **false**.
   - `production`이면 `APP_PAYMENT_MOCK_ALLOWED=true`로 잘못 설정해도 false + 기동 시 WARN 1회.
   - `liveExecutionAllowed()`는 지금처럼 false 유지(P1·사용자 승인 후 별도).
2. **중앙 차단**: `PaymentProviderRegistry.require()`에서 adapterCode `MOCK`이면 `guard.mockAllowed()` 확인 → 아니면 `PaymentGatewayException("MOCK_DISABLED")`. `MockPaymentAdapter.implemented()`도 guard 결과 반환. → 주문 생성·승인·웹훅·환불·관리자 테스트 전부 같은 관문 통과.
3. 모든 판단을 `environment` 문자열이 아니라 **adapterCode/providerId 기준**으로도 검사: `PaymentService` L301·L423·L561·L663, `PaymentMethodGate.available`, `PaymentOrderService` L95·L337(`MockPaymentProvider.CODE`), `PaymentCallbackController`.
4. **관리자 활성화 금지**: `updateProvider`에서 MOCK adapter의 `enabled=true` 또는 environment 변경을 mockAllowed=false일 때 403 `MOCK_DISABLED`. MOCK provider의 environment는 `MOCK` 외 값으로 바꿀 수 없게(어느 환경에서든).
5. **목록 제외**: `providerViews()`/`/api/payments/methods`에서 mockAllowed=false면 MOCK 행 숨김(관리자 화면엔 "운영 비활성" 표시만).
6. **크레딧 지급 최종 방어**: 크레딧 원장 지급 지점(결제 PAID → credit grant)에서 order.provider/adapter가 MOCK이고 mockAllowed=false면 지급 거부 + 감사 로그.
7. **DB 기본값(신규 V86 등)**: 데이터 변경은 하지 않는 편이 안전(Dev MOCK 테스트 보존). Production 차단은 코드로 보장. 필요 시 Production 초기 설정 스크립트에서 MOCK 비활성(Phase 8, 승인 후).
8. 레거시 `POST /api/credits/charge`는 `app.credits.allow-legacy-self-charge=false` 기본 확인(테스트 포함).

## P0 필수 테스트 (지시문 2.3, 모두 PASS 필요)
빈 Postgres(Testcontainers 또는 CI 서비스 컨테이너)에 V1→최신 적용, `RAILWAY_ENVIRONMENT_NAME=production` 재현 IT + Dev 재현 IT:
1. 기본 관리자(`superadmin@audition.local`) 로그인 불가(401/403), 기존 토큰 무효
2. 공개된 초기 비밀번호로 어떤 계정도 로그인 불가 (테스트에서는 V17 주석 값을 파일에서 읽어 사용 — 테스트 코드에 비밀번호 리터럴 넣지 않기)
3. Railway env로 운영 관리자 생성 → 로그인 성공
4. 같은 env로 재기동 시 중복 생성 없음(관리자 1명, id 동일)
5. 재기동 후 비밀번호·세션 유지(회전 ID 변경 없으면 해시·credential_version 불변)
6. 운영 환경 MOCK 주문 생성 403/`MOCK_DISABLED`
7. 운영 환경 MOCK 승인·웹훅·callback·관리자 MOCK 테스트 모두 거부, 크레딧 잔액·원장 불변
8. 운영 환경 관리자 MOCK `enabled=true`/environment 변경 거부
9. `RAILWAY_ENVIRONMENT_NAME` 누락 + 프로필 없음 → MOCK 차단
10. `APP_PAYMENT_MOCK_ALLOWED=true`인데 production → 차단
11. environment를 TEST로 바꾼 MOCK provider 우회 시도 → 차단(직접 API 호출)
12. Development(`RAILWAY_ENVIRONMENT_NAME=development`, `APP_PAYMENT_MOCK_ALLOWED=true`) MOCK 주문→승인→크레딧 지급 정상
13. 기존 크레딧 지원·포인트 지원·출석/포인트 정책 회귀 테스트 정상
14. Dev 부트스트랩 관리자 동작(기존 `SuperAdminBootstrapRunnerTest`) 유지
→ Railway Dev에 `APP_PAYMENT_MOCK_ALLOWED=true` 추가가 필요하면 **PR에 명시하고 Grok Bot이 Dev 변수만 설정**(Codex는 Railway 변경 금지).

---

## P1 — PayPal 운영 결제 (첫 정식 출시 포함)
대상: `application/payment/gateway/PayPalAdapter.java`, `GatewayTypes.java`, `PaymentGateway.java`, `PaymentService.java`, `api/GlobalPaymentController.java`, 결제 주문/원장/환불/정산 서비스, 웹 `frontend/web/src/app/[locale]/credits/*`(PayPal 페이지 없음), 모바일 결제 진입.
- 환경 분리: TEST→`https://api-m.sandbox.paypal.com`, LIVE→`https://api-m.paypal.com` (LIVE 실행은 `liveExecutionAllowed()` 차단 유지).
- 서버 주문 생성 `POST /v2/checkout/orders`(intent CAPTURE, 서버 금액, `custom_id`=orderNo, `PayPal-Request-Id` 멱등키) + 웹 결제 페이지(JS SDK/approve 링크) + 모바일 진입.
- capture `POST /v2/checkout/orders/{id}/capture` 후 금액·통화·custom_id 대조, **capture ID 저장**(신규 마이그레이션), 중복 승인·중복 지급 방지.
- 환불 `POST /v2/payments/captures/{capture_id}/refund`(전액/정책상 부분), 상태 조회, 크레딧 회수·원장·국가 정산 조정.
- 웹훅 `POST /v1/notifications/verify-webhook-signature`(PAYPAL-TRANSMISSION-ID/TIME/SIG, PAYPAL-CERT-URL, PAYPAL-AUTH-ALGO, webhook_id, 원문) → `SUCCESS`만 처리, 이벤트 ID 중복 방지. PAYMENT.CAPTURE.COMPLETED/DENIED/REFUNDED/REVERSED.
- 테스트: `PayPalAdapterTest`, `GlobalPaymentFlowIT`, `PaymentStabilizationIT` 확장(MockWebServer). 실제 Sandbox 검증은 사용자 Sandbox 앱 자격 확보 후 Grok Bot이 Dev에서 — 내부 MOCK과 구분 보고.

## P2 — Android 운영 설정
`frontend/mobile/app.config.ts`, `eas.json`, `frontend/web/src/app/.well-known/assetlinks.json/route.ts`.
- production 프로필 API/Web URL·allowed hosts를 env 주입(현재 `frontend-production-8613a.up.railway.app` 하드코딩).
- production `googleServicesFile`을 EAS file 변수(`GOOGLE_SERVICES_JSON`)로. 미확보 시 푸시 비활성으로 안전 빌드.
- App Links intent filter 프로필별 호스트(운영 호스트 미확정 시 production autoVerify 비활성), assetlinks SHA-256 env 목록.
- `appVersionSource: remote` 유지, runtimeVersion 정책 문서화. 빌드·OTA 발행 금지. 테스트: `npx tsc --noEmit && npx jest --ci`.

## P2-B — Bilibili Production 기능 플래그
- Backend `APP_VIDEO_BILIBILI_ENABLED`(기본: production=false, development=true; 판단은 P0 가드와 같은 fail-closed 방식) → 영상 URL 검증/저장 API에서 Bilibili 신규 등록 거부(`VIDEO_PROVIDER_DISABLED`), 공개 조회 응답에서 Bilibili 영상은 `playable=false`(링크만 또는 숨김 — 사용자 결정, 기본 숨김).
- Web/Mobile: `/api/public/config`(또는 기존 설정 API)로 플래그 전달 → 플레이어·URL 입력 안내에서 Bilibili 제외. 하드코딩 금지.
- 기존 데이터 삭제 금지. Dev 기능·테스트 유지. 테스트: 플래그 on/off 각각 백엔드 IT + 웹/모바일 유닛.

## P3 — 신규 DB 시드 검증
빈 DB V1→최신 IT: 기본 관리자 비활성, MOCK 운영 비활성, auditions/QA 0, V43 제약, 재실행 무변경. `country_minor_policies`가 "Dev 기본값" 메모로 생성됨 → 운영 확정 전 표시(값 변경은 사용자 결정). `spring.flyway.repair-on-migrate: true`의 Production 적합성 검토.

## P4 — 운영 서버 설정
`APP_CORS_ALLOWED_ORIGINS`, `app.public-base-url`, Next `BACKEND_PROXY_ORIGIN`(사설 주소 가능 여부), healthcheck `/api/health`, Prod 메모리, 레거시 `AWS_*`/`APP_ALLOW_LEGACY_CREDIT_CHARGE` 정리안, R2 Prod 전용 버킷 변수 전환안(아래 PRODUCTION_READINESS §3). Railway 변수 변경은 하지 말고 목록만 PR에.

## P5 — 전체 테스트/회귀
- Backend `cd backend && JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n=')" mvn -B verify` (직전 unit 362 + IT 134, S3 IT 1 skip)
- Web `cd frontend/web && npm ci && npm run lint && npx tsc --noEmit && npx jest --ci && npm run build` (직전 224)
- Mobile `cd frontend/mobile && npm ci --legacy-peer-deps && npx tsc --noEmit && npx jest --ci` (직전 109)

## 완료 보고
PR 번호·변경 파일·신규 Flyway·CI 결과/테스트 수·develop 병합 커밋·Railway Dev 배포 ID·남은 차단·사용자 승인 필요 사항을 `RELEASE_PROGRESS.md`에 추가.
