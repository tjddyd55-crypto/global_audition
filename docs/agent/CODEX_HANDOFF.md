# CODEX_HANDOFF — 개발 지시 (정식 출시 준비)

> **t189u(2026-11-30) 변경: 기본 개발은 Cursor(Composer 2.5).** 아래 P1~P5는 Cursor 담당으로 전환. **Codex는 보조**(독립 코드 리뷰, 복잡한 오류 분석, 특별 기술 검증)로만 쓰고, Cursor가 수정 중인 파일은 건드리지 않는다. 진행 보고는 `CURSOR_DEV_REPORT.md`.

갱신: 2026-11-30 KST (Grok Bot). 기준 develop `36aecaa`(P0 병합) 이후 HEAD, main `a714ba9a…`(ruleset 보호: PR + 필수 검사 `release-gate`, 우회 불가), Flyway 최신 V85 → 신규는 **V86부터**.
Codex 작업 폴더: `C:\Users\tjddy\Documents\ChatGPT\오디션 플랫폼\global_audition` (develop, 미커밋 0건). 새 클론 금지, `reset --hard`/`clean` 금지. `git fetch && git switch -c <branch> origin/develop`.
Codex: 보조 전용. 사용 시 Grok Bot이 범위를 지정(`/workspace/검증결과/codex-resume-prompt.md`). Codex 사용량 재설정을 기다리지 않는다.

## 공통 금지
main 병합(= Production 배포, 아래 "main 자동 배포" 참고) · Production 배포/DB 쓰기 · R2 변경 · LIVE 결제/키 · 정산 지급 · production OTA · Play 출시 · S25 · 유료 서비스 · 기존 Flyway(V1~V85) 수정 · 정책값(가격·지원비·포인트량·정산율·연령) 확정 · 비밀값 출력/커밋 · 완료 기능 재개발.
작업 단위: 브랜치 → PR → CI(backend-tests, frontend-checks) → develop 병합 → Railway Dev SUCCESS 확인 → `docs/agent/RELEASE_PROGRESS.md`에 결과 추가.

---

## P0 — 완료 (Grok Bot, PR #184, develop `36aecaa`) · 재작업 금지
- V84 시드 관리자 비활성화, V85 부트스트랩 회전 상태, `SuperAdminBootstrapRunner` Production 모드, `PaymentEnvironmentGuard` fail-closed, MOCK 어댑터 기준 중앙 차단(레지스트리·주문·승인·웹훅·환불·콜백·크레딧 지급·관리자), 사용자 성공 콜백 MOCK 전용.
- 테스트: `SuperAdminProductionBootstrapIT`, `ProductionMockPaymentBlockIT`, `DevelopmentMockPaymentIT`, `PaymentEnvironmentGuardTest`, `SuperAdminBootstrapRunnerTest`(2.3 #1~#14). CI unit 372 / IT 144(skip 1).
- 신규 Flyway는 **V86부터**. 결제 코드에서 MOCK 판단은 `PaymentEnvironmentGuard.permits(adapterCode, environment)` / `MockPaymentDisabledException`을 재사용할 것(environment 문자열만 보는 새 검사 금지).
- Railway: Dev Backend `APP_PAYMENT_MOCK_ALLOWED=true` 설정됨. Prod에는 넣지 않음. Prod 관리자 변수(`BOOTSTRAP_SUPER_ADMIN_EMAIL/PASSWORD`, 선택 `..._ROTATION_ID`)는 사용자가 Phase 8 직전에 직접 입력.

## P1 — 토스페이먼츠 통합 결제 검토 (Cursor) · PayPal 직접 = DEFERRED
- t188u: 결제는 토스페이먼츠 통합(국내 + 해외 카드 + 토스 경유 PayPal). 해외 승인 범위는 토스 심사 대기 → 승인 범위 확인 후 필요한 개발만.
- 지금 할 일: 기존 Toss 어댑터가 해외 카드·토스 경유 PayPal을 같은 결제위젯/API로 받을 수 있는지 호환성 검토, PayPal 직접 어댑터는 **코드 유지 + Prod 비활성** 확인.
- 아래 PayPal 직접 연동 상세는 **보류(참고용)**. 토스 해외 계약이 PayPal을 포함하지 않을 때만 재검토.

### (보류) PayPal 직접 연동 상세
대상: `application/payment/gateway/PayPalAdapter.java`, `GatewayTypes.java`, `PaymentGateway.java`, `PaymentService.java`, `api/GlobalPaymentController.java`, 결제 주문/원장/환불/정산 서비스, 웹 `frontend/web/src/app/[locale]/credits/*`(PayPal 페이지 없음), 모바일 결제 진입.
- 환경 분리: TEST→`https://api-m.sandbox.paypal.com`, LIVE→`https://api-m.paypal.com` (LIVE 실행은 `liveExecutionAllowed()` 차단 유지).
- 서버 주문 생성 `POST /v2/checkout/orders`(intent CAPTURE, 서버 금액, `custom_id`=orderNo, `PayPal-Request-Id` 멱등키) + 웹 결제 페이지(JS SDK/approve 링크) + 모바일 진입.
- capture `POST /v2/checkout/orders/{id}/capture` 후 금액·통화·custom_id 대조, **capture ID 저장**(신규 마이그레이션), 중복 승인·중복 지급 방지.
- 환불 `POST /v2/payments/captures/{capture_id}/refund`(전액/정책상 부분), 상태 조회, 크레딧 회수·원장·국가 정산 조정.
- 웹훅 `POST /v1/notifications/verify-webhook-signature`(PAYPAL-TRANSMISSION-ID/TIME/SIG, PAYPAL-CERT-URL, PAYPAL-AUTH-ALGO, webhook_id, 원문) → `SUCCESS`만 처리, 이벤트 ID 중복 방지. PAYMENT.CAPTURE.COMPLETED/DENIED/REFUNDED/REVERSED.
- 사용자 성공 콜백은 이미 MOCK 전용(P0). PayPal 승인은 서버 capture와 검증된 웹훅으로만 PAID 처리할 것.
- 테스트: `PayPalAdapterTest`, `GlobalPaymentFlowIT`, `PaymentStabilizationIT` 확장(MockWebServer). 실제 Sandbox 검증은 사용자 Sandbox 앱 자격 확보 후 Grok Bot이 Dev에서 — 내부 MOCK과 구분 보고.

## P2 — Android 운영 설정
`frontend/mobile/app.config.ts`, `eas.json`, `frontend/web/src/app/.well-known/assetlinks.json/route.ts`.
- production 프로필 API/Web URL·allowed hosts를 env 주입(현재 `frontend-production-8613a.up.railway.app` 하드코딩).
- production `googleServicesFile`을 EAS file 변수(`GOOGLE_SERVICES_JSON`)로. 미확보 시 푸시 비활성으로 안전 빌드.
- App Links intent filter 프로필별 호스트(운영 호스트 미확정 시 production autoVerify 비활성), assetlinks SHA-256 env 목록.
- `appVersionSource: remote` 유지, runtimeVersion 정책 문서화. 빌드·OTA 발행 금지. 테스트: `npx tsc --noEmit && npx jest --ci`.

## P2-B — Bilibili Production 기능 플래그
- 구조 메모(Grok Bot 조사): Bilibili 판정은 정적 유틸 `application/media/VideoLinks`(`audition()`/`embeddable()`/`bilibili()`)에 있고 호출처는 `ApplicationValidationService`, `ApplicationRoundSubmissionService`, `MeApplicationService`, `MyChannelService`, `ApplicationVideoService`, `VideoLinkController`(`/api/me/video-links/resolve`). 정적 상태를 쓰지 말고 정책 빈(예: `VideoProviderPolicy`)을 주입해 검증 후 호출할 것. 프론트 사용처: web `shared/audition/{videoLinks,bilibili}.ts`, `shared/utils/videoEmbed.ts`, `components/video/*`, `components/vote/VoteInlineVideo.tsx`, 지원/채널 편집 페이지; mobile `features/media/{videoPlayback,BilibiliPreview,NativeVideoPlayer}`, `features/vote/VoteInlineVideo.tsx`, `app/auditions/[id]/apply.tsx`, `app/studio/channel.tsx`, `app/applications/[id].tsx`.
- Backend `APP_VIDEO_BILIBILI_ENABLED`(기본: production=false, development=true; 판단은 P0 가드와 같은 fail-closed 방식) → 영상 URL 검증/저장 API에서 Bilibili 신규 등록 거부(`VIDEO_PROVIDER_DISABLED`), 공개 조회 응답에서 Bilibili 영상은 `playable=false`(링크만 또는 숨김 — 사용자 결정, 기본 숨김).
- Web/Mobile: `/api/public/config`(또는 기존 설정 API)로 플래그 전달 → 플레이어·URL 입력 안내에서 Bilibili 제외. 하드코딩 금지.
- 기존 데이터 삭제 금지. Dev 기능·테스트 유지. 테스트: 플래그 on/off 각각 백엔드 IT + 웹/모바일 유닛.

## P3 — 신규 DB 시드 검증
빈 DB 운영 재현은 Grok Bot이 P0 직후 수행(V1→V85, 시드 SUSPENDED, 관리자 0명 시 ERROR, 관리자 생성·재기동 유지, auditions 0) → 남은 일: 이를 CI IT로 고정(V43 제약·재실행 무변경 포함). `country_minor_policies`가 "Dev 기본값" 메모로 생성됨 → 운영 확정 전 표시(값 변경은 사용자 결정). `spring.flyway.repair-on-migrate: true`의 Production 적합성 검토.

## P4 — 운영 서버 설정
`APP_CORS_ALLOWED_ORIGINS`, `app.public-base-url`, Next `BACKEND_PROXY_ORIGIN`(사설 주소 가능 여부), healthcheck `/api/health`, Prod 메모리, 레거시 `AWS_*`/`APP_ALLOW_LEGACY_CREDIT_CHARGE` 정리안, R2 Prod 전용 버킷 변수 전환안(아래 PRODUCTION_READINESS §3). Railway 변수 변경은 하지 말고 목록만 PR에.

## P5 — 전체 테스트/회귀
- Backend `cd backend && JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n=')" mvn -B verify` (P0 후 unit 372 + IT 144, S3 IT 1 skip)
- Web `cd frontend/web && npm ci && npm run lint && npx tsc --noEmit && npx jest --ci && npm run build` (직전 224)
- Mobile `cd frontend/mobile && npm ci --legacy-peer-deps && npx tsc --noEmit && npx jest --ci` (직전 109)

## 완료 보고
PR 번호·변경 파일·신규 Flyway·CI 결과/테스트 수·develop 병합 커밋·Railway Dev 배포 ID·남은 차단·사용자 승인 필요 사항을 `RELEASE_PROGRESS.md`에 추가.
