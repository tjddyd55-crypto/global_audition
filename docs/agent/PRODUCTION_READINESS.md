# PRODUCTION_READINESS — 운영 환경 점검 (읽기 전용)

마지막 갱신: 2026-11-29 KST (Grok Bot). 비밀값은 기록하지 않는다(이름·일치 여부만).
이전 상세 계획: Codex 보고서 `검증결과/global-audition-production-cutover-preparation.md`(사용자 PC, 2026-11-28).

## 전체 판정: NO-GO

## 1. Railway Production
| 항목 | 상태 | 확인 내용 |
| --- | --- | --- |
| Backend 서비스 | PARTIAL | repo main, root `backend`, Railpack 빌더, 시작 명령은 `backend/railway.toml`(힙 512MB 상한, 기본 명령). Dev는 `start-development-memory.sh` + 1GB 제한. Prod 리소스 제한·healthcheck 경로 미설정 |
| Frontend 서비스 | PARTIAL | repo main, root `frontend/web`, Railpack. Prod `BACKEND_PROXY_ORIGIN` = Prod 공개 Backend 도메인(Dev와 다름). 사설 주소 사용 여부는 Codex P4 검토 |
| 마지막 배포 | NOT TESTED | Backend 2026-03-19 FAILED, frontend 2026-03-29 FAILED, 이후 배포 모두 REMOVED. 당시 로그는 보존되지 않아 원인 미확정(추측 금지). 후보 SHA를 격리 리허설해야 함 |
| 환경변수 이름(Backend) | PARTIAL | Prod: `DATABASE_URL, SPRING_DATASOURCE_*, JWT_SECRET, R2_*, AWS_*(레거시), APP_ALLOW_LEGACY_CREDIT_CHARGE=false`. Dev에만 있음: `APP_ANDROID_PUSH_ENABLED, BOOTSTRAP_SUPER_ADMIN_*`. 둘 다 없음: `APP_CORS_ALLOWED_ORIGINS, APP_ANDROID_PUSH_ACCESS_TOKEN` |
| Dev/Prod 분리 | PASS | DB 비밀번호·JWT_SECRET·R2 버킷·R2 키·R2 공개 URL 모두 Prod≠Dev(해시 비교). DB 호스트는 환경별 사설망 `postgres.railway.internal` |
| CORS | PARTIAL | `APP_CORS_ALLOWED_ORIGINS` 미설정 → 기본 localhost만. 같은 Origin Next 프록시 구조라 운영 도메인 확정 후 결정 |
| Health | NOT TESTED | 앱 `/api/health` 존재(로컬 리허설 200). Railway healthcheck 미설정 |
| 대기 변경 | 확인 필요 | Prod에 2026-03-26 생성된 빈 staged patch 1건(변경 0) — 손대지 않음 |

## 2. Production DB
상세: `RELEASE_PROGRESS.md`. 재구축 완료(빈 `railway` DB, PG 17.12, 공개 TCP 제거). 앱 스키마 미적용. 볼륨 `ed4be631`(Prod 500MB 분리) 삭제는 Dev와 ID 공유로 보류.

## 3. Cloudflare R2
| 버킷 | 용도 | 상태 |
| --- | --- | --- |
| `global-audition-dev` | Dev Backend `R2_BUCKET` | 유지 |
| `platform-assets` (2026-03-24) | Prod Backend `R2_BUCKET` | 존재. 내용·토큰 범위·공개 URL 미확인 — 쓰기/삭제 안 함 |
| (`AWS_BUCKET`=global-audition) | Prod 레거시 변수 | R2 목록에 없음 → 레거시 변수 정리 필요(Codex P4/사용자 확인) |
버킷 이름 확정·Prod 토큰 버킷 범위는 사용자 확인 필요. S3 통합 테스트 스킵 1건은 Dev 전용 테스트 버킷이 있으면 재검증 가능.

## 4. Firebase / FCM
| 항목 | 상태 |
| --- | --- |
| Dev Firebase | `global-audition-dev-512607` 존재(Dev 푸시 검증에 사용) |
| Prod Firebase | **없음**(계정 내 GA 프로젝트는 Dev 하나). 새 프로젝트 생성은 사용자 승인 필요 → BLOCKED |
| 앱 설정 | `app.config.ts`는 preview 프로필에서만 `GOOGLE_SERVICES_JSON` 사용 → 운영 FCM 미구성 (WAITING FOR CODEX P2) |

## 5. Expo EAS / Android
| 항목 | 상태 |
| --- | --- |
| 계정 | EAS CLI(사용자 PC) 로그인 tjddyd55 |
| 채널 | `preview→preview`, `production→production` |
| 최신 OTA | preview 그룹 `2050bff6-cf38-474e-951c-081a103fe9a9` (runtime 1.1.2, PR #179) |
| EAS 클라우드 빌드 | 최신 2026-11-07 preview 1.0.0(1). **1.1.x APK는 EAS 클라우드 목록에 없음**(로컬 빌드로 추정). production AAB 빌드 이력 없음, production-apk 1건(2026-04-23, 1.0.0) |
| eas.json production | `app-bundle`, autoIncrement, API = `frontend-production-8613a.up.railway.app`(임시 Railway 도메인) |
| App Links | intent filter `autoVerify`는 preview 호스트만. 웹 `/.well-known/assetlinks.json` 라우트 존재 |
| 서명/Play | Play Console 계정 '올인원솔루션' (2026-11-27 조직 계정 전환 메일). GA 앱 등록·versionCode·앱 서명 SHA-256 미확인 → 사용자 로그인 필요 |
| 자격 증명 | `eas credentials`는 대화형이라 미조회. 사용자 PC에서 확인 필요 |

## 6. 도메인 / SSL
운영 커스텀 도메인 없음. Railway 기본 도메인만(`frontend-production-8613a`, `backend-production-b968`). 도메인 구매·DNS는 사용자 결정 → BLOCKED.

## 7. 결제
| 공급자 | 상태 | 근거 |
| --- | --- | --- |
| MOCK | **FAIL** | 신규 설치 시 enabled, Prod에서 가드가 작동하지 않음(RELEASE_PROGRESS 참조) |
| Toss 국내 | BLOCKED | DB 기본값 NOT_CONFIGURED/TEST. Gmail에 토스 가맹점 계약·심사 메일 없음(소비자 영수증만). 가맹점·MID·LIVE 키 상태는 사용자 확인 필요 |
| Toss 해외 | BLOCKED | APPROVAL_PENDING 기본값, 승인 증빙 없음 |
| PayPal | FAIL(코드) | 아래 분석. Gmail에는 개인 PayPal 계정 메일만, 비즈니스/개발자 계정 증빙 없음 |
| LIVE 실행 | 차단됨 | `PaymentEnvironmentGuard.liveExecutionAllowed()`가 항상 false |

PayPal 어댑터(`PayPalAdapter.java`) vs 공식 문서:
- API 주소가 `https://api-m.sandbox.paypal.com` 상수 → LIVE(`https://api-m.paypal.com`) 분리 없음.
- `createSession`이 서버에서 `POST /v2/checkout/orders`를 만들지 않고 `/credits/paypal?orderNo=` 경로만 반환. 웹에 `/[locale]/credits/paypal` 페이지 없음 → 결제 흐름 자체가 미완성.
- `confirm`이 capture 응답의 금액·통화·`custom_id/reference_id`를 주문과 대조하지 않고, `providerTxId`에 capture ID가 아닌 order ID 저장.
- `refund`는 항상 `PAYPAL_REFUND_REQUIRES_CAPTURE_ID` 예외 (공식: `POST /v2/payments/captures/{capture_id}/refund`).
- 웹훅은 자체 HMAC 비교. 공식은 `POST /v1/notifications/verify-webhook-signature`(transmission_id, transmission_time, cert_url, auth_algo, transmission_sig, webhook_id, webhook_event) → `verification_status=SUCCESS`.

## 8. Google 번역
Prod Backend에 번역 관련 env 없음. 설정은 DB `platform_translation_settings`(신규 설치 시 provider=GOOGLE_CLOUD_TRANSLATION, 키 없음) + 관리자 화면. Google Cloud 프로젝트·API·예산·쿼터는 사용자 로그인 필요 → BLOCKED. 일괄 번역 실행 안 함.

## 9. Bilibili
공식 외부 플레이어 문서는 임베드 방법만 제공. bilibili 사용자 약관(국제판) 4.3: "별도 규정이 없으면 서비스는 비상업적 목적에 한함". 상업적 오디션 서비스 노출은 서면 허가 필요(비즈니스 문의 bd@bilibili.com). → BLOCKED(사용자 결정: 문의 여부 / 운영 노출 보류). 문의 발송은 승인 전 하지 않음.

## 10. 운영 정책 자료
저장소·웹에 이용약관·개인정보처리방침·환불정책 페이지 없음(웹 `[locale]` 라우트에 terms/privacy 없음). 미성년자 정책·크레딧·포인트·정산 정책은 관리자 설정(DB)으로만 존재. 법률 검토 필요 → BLOCKED(사용자/법무).

## 11. 중국 본토
본토 회선 없음 → NOT TESTED. 기존 국가 출시와 분리.

## 사용자 로그인/승인이 필요한 항목
1. Railway: Prod 볼륨 `ed4be631`(Prod 인스턴스 500MB) 삭제 여부 — Dev와 같은 볼륨 ID라 대시보드에서 환경 범위 확인 후 결정
2. 운영 도메인 확보·DNS
3. Prod Firebase 프로젝트 생성(또는 Dev 프로젝트에 운영 앱 추가) 승인
4. Google Play Console: GA 앱 등록 여부, 앱 서명 SHA-256, 최신 versionCode
5. Toss 가맹점 계약·MID·LIVE 키·해외결제 승인 상태
6. PayPal 비즈니스 계정·Sandbox/LIVE 앱 자격 증명 (첫 출시 포함 여부 결정)
7. Google Cloud 번역 운영 프로젝트·결제·예산
8. R2 Prod 버킷(`platform-assets`) 확정과 토큰 범위
9. Bilibili 상업 이용 문의 여부
10. 이용약관·개인정보·환불·미성년자 정책 확정(법률 검토)
11. 운영 초기 관리자 계정 생성 방식(V17 계정 처리)
