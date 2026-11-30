# PRODUCTION_READINESS — 운영 환경 점검 (읽기 전용)

마지막 갱신: 2026-11-30 21시대 KST (Grok Bot, t188u·t189u 반영). 비밀값은 기록하지 않는다(이름·일치 여부만).
이전 상세 계획: Codex 보고서 `검증결과/global-audition-production-cutover-preparation.md`(사용자 PC, 2026-11-28).

## 전체 판정: NO-GO

## 0. 2026-11-30 운영 준비 보고 (t188u·t189u, 읽기 전용 · 생성·결제 없음)
| 항목 | 상태 | 확인 내용 / 계획 |
| --- | --- | --- |
| 결제 구조 | DEFERRED(PayPal 직접) / BLOCKED(토스 심사) | 토스페이먼츠 통합 결제(국내 + 해외 카드 + 토스 경유 PayPal). 해외 승인 범위는 토스 심사 대기. PayPal 직접 연동은 보류(코드 유지, Prod 비활성). 문의 초안 `docs/agent/toss-inquiry-draft.md`(미발송). Gmail에 토스 가맹 심사·계약 메일 없음(소비자 영수증만) → MID·심사 상태는 사용자가 상점관리자에서 확인 필요 |
| R2 `global-audition-prod` | BLOCKED(승인 필요) | 2026-11-30 버킷 목록 조회: **없음**(GA는 `global-audition-dev`만). 계획 §3 유지. 비용: 무료 구간 저장 10GB-월, Class A 100만·Class B 1,000만 요청/월, 송신(egress) 무료. 초과 시 저장 US$0.015/GB-월, Class A US$4.50/100만, Class B US$0.36/100만. 초기 이미지 규모(수 GB 이하)면 **월 US$0 예상**. 버킷 생성은 무료지만 지시에 따라 생성하지 않음 |
| Firebase Prod | BLOCKED(승인 필요) | Spark(무료) 새 프로젝트 `global-audition-prod`(예) → Android 앱 `com.globalaudition.app` 등록 → `google-services.json`을 EAS 파일 변수로(P2, Cursor) → FCM v1 서비스 계정 키는 Railway Prod 비밀 변수(값 출력 금지). FCM 자체 무료, Spark는 결제수단 없음 → 과금 불가. Analytics 비활성 가능 |
| Google 번역 | BLOCKED(승인 필요) | 코드 한도 기본값 §8(전체 월 200만 자 상한 → 최대 약 US$30~40/월). Google NMT 월 50만 자 무료, 이후 US$20/100만 자. 비용 제한 방법: ① 앱 내부 한도(이미 구현, 관리자 설정) ② Cloud Billing 예산 알림(알림만, 자동 차단 아님) ③ API 할당량(일일 문자 수) 제한으로 실질 차단 ④ (선택) 예산 알림 → Pub/Sub → 결제 비활성화. 월 **$50는 검토안**(확정 아님). 별도 GCP 프로젝트 사용, ONE FC 프로젝트 사용 금지 |
| 도메인 / SSL | BLOCKED(사용자 결정) | 커스텀 도메인 없음(Prod frontend `frontend-production-8613a.up.railway.app`, Backend `backend-production-b968.up.railway.app`). Railway 기본 도메인 인증서 Let's Encrypt, 만료 2027-02-24 → 정상. Prod 서비스는 실행 중 배포가 없어 404(2026-10-23 이후 REMOVED, 의도된 상태). 도메인 확정 후 Railway 커스텀 도메인 → SSL 자동 발급 |
| Play Console | BLOCKED(사용자 로그인) | 필요 항목 §7-1: 앱 생성(`com.globalaudition.app`), 앱 서명 키 SHA-256(assetlinks용), 데이터 보안 양식, 콘텐츠 등급, 대상 연령(미성년 포함 여부 → 가족 정책), 개인정보처리방침 URL(도메인 필요), 내부 테스트 트랙, 디지털 상품 결제 정책(Play 결제 vs 외부 결제) 결정 |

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
| 버킷 | 사용처 | 판단 |
| --- | --- | --- |
| `global-audition-dev` | GA Dev Backend `R2_BUCKET`, 공개 URL `pub-…r2.dev` | Dev 전용 유지 |
| `platform-assets` | GA **Prod** Backend `R2_BUCKET`(공개 URL `cdn.platform-assets.com`) **+ 다른 프로젝트**(PC 저장소 `insurance`, `insurance-mobile`, `im-month-cal`, `im-widget-qa3`, `invitation` 코드·설정에서 참조) | **공유 버킷 → GA Prod에 그대로 쓰면 안 됨** |
| `AWS_BUCKET=global-audition` | GA Prod 레거시 변수 | R2에 해당 버킷 없음 → 미사용/정리 대상 |

분리 제안(삭제 없음, 실행은 사용자 승인 후):
1. 신규 버킷 `global-audition-prod` 생성(R2 무료 구간: 저장 10GB/월, Class A 100만·Class B 1,000만 요청/월 — 초과 시 과금. 생성 자체는 무료지만 사용자 승인 후 진행).
2. 이 버킷 **하나에만** Object Read & Write 권한인 API 토큰 발급 → Prod Backend `R2_ACCESS_KEY/R2_SECRET_KEY/R2_BUCKET` 교체(값은 사용자가 Railway에 직접 입력하거나 승인 후 Grok이 입력, 출력 금지).
3. 공개 이미지(프로필·공고·썸네일)는 운영 도메인 확정 후 `cdn.<운영도메인>` 커스텀 도메인 연결(임시로 r2.dev 공개 URL은 운영 비권장). 계약 문서 등 비공개 파일은 공개 경로와 prefix 분리(`private/…`) + 서명 URL만, 공개 버킷 정책에서 제외 — 현재 코드의 비공개 파일 처리 방식은 Codex P4에서 확인.
4. CORS: 업로드는 Backend 경유이므로 버킷 CORS 불필요(application.yml 주석과 일치). 
5. `platform-assets`와 다른 프로젝트 파일은 그대로 둔다. GA Prod가 과거에 이 버킷에 쓴 파일이 있는지는 prefix 목록 조회가 필요(읽기 전용, 토큰 필요) — 미확인.

## 4. Firebase / FCM
현재: GA Firebase 프로젝트는 `global-audition-dev-512607`(Development) 하나. Production 프로젝트 없음 → BLOCKED(생성 승인 필요).

분리 계획(아무것도 생성하지 않음):
1. 비용: FCM은 Spark(무료) 요금제에서 무제한 무료. Blaze 전환·결제 계정 연결 불필요(Functions/Storage 등을 쓰지 않는 한).
2. 사용자 승인 후 Firebase 콘솔에서 새 프로젝트(예: `GLOBAL AUDITION`, ID 예 `global-audition-prod`) 생성, Google Analytics 비활성 가능.
3. Android 앱 등록: 패키지 `com.globalaudition.app`, SHA-1/SHA-256은 Play 앱 서명 + EAS 업로드 키 둘 다 등록 → `google-services.json` 다운로드(비밀은 아니지만 저장소 커밋하지 않고 EAS 파일 변수 `GOOGLE_SERVICES_JSON`(production 환경)로 등록).
4. FCM HTTP v1 서비스 계정 키 생성 → `eas credentials`(Android › production › Google Service Account Key for FCM V1)에 업로드. 키 파일은 채팅·저장소에 두지 않음.
5. Backend 푸시 발송 변수(`APP_ANDROID_PUSH_ENABLED`, `APP_ANDROID_PUSH_ACCESS_TOKEN`=Expo 액세스 토큰)는 Prod에서 별도 토큰으로. Dev 설정은 그대로.
6. Codex P2: production 프로필이 `GOOGLE_SERVICES_JSON`을 받도록 수정. 검증은 Play 내부 테스트 AAB로.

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
- 조사 범위(읽기 전용): 저장소 develop 전체, 사용자 PC `Documents`·`Desktop`·`Downloads`·Codex 검증결과 폴더의 md/txt/json/pdf/html/docx, Gmail(도메인·등록기관 메일), Cloudflare 계정.
- 결과: **구매한 GLOBAL AUDITION 도메인 흔적 없음.** 저장소에는 패키지명 `com.globalaudition.app`과 예시 `my-domain.com`뿐. 사용자 소유로 보이는 `platform-assets.com`(R2 CDN, 다른 프로젝트 공용)만 확인.
- 따라서 사전 검증은 Railway 기본 주소(`frontend-production-8613a.up.railway.app`)로 진행. 정식 도메인은 사용자 결정(구매 안 함). 도메인 확정 후: Railway 커스텀 도메인 → SSL 자동, CORS·쿠키·공유 URL·App Links·assetlinks·eas.json 갱신.

## 6-1. main 자동 배포 차단 · main 보호 규칙 (적용 완료, 2026-11-29 KST, 승인 t185u)

### Railway Production 자동 배포 OFF
Railway API `deploymentTriggerDelete`로 Prod 트리거 2건을 삭제했다. 서비스의 GitHub 소스 연결(repo, root)은 그대로이고, 배포는 하지 않았다. 앞으로 Prod 배포는 사용자 승인 후 대시보드에서 수동("Deploy Latest Commit" 등)으로만 한다.

| 서비스 | 변경 전 트리거 ID | repo / branch | checkSuites | root | 변경 후 |
| --- | --- | --- | --- | --- | --- |
| Backend `33be58b8-…` | `43b8cc6e-b8bd-46bb-8cf5-eebe1399ebc2` | tjddyd55-crypto/global_audition / main | false | `backend` | 트리거 0건 |
| frontend `4858cd4c-…` | `5344ff0a-cad7-441f-a292-0f6769b8bae3` | tjddyd55-crypto/global_audition / main | false | `frontend/web` | 트리거 0건 |
| Postgres | 없음 | - | - | - | 변화 없음 |

Development(`8889f456-…`)는 변경 전후 동일: Backend 트리거 `7f6a82f0-9a2b-4f5c-aa2a-4a46c0a93211`, frontend 트리거 `b5ab1a9d-941c-4167-9ef9-461ba2e128df`, 둘 다 develop, checkSuites false.

복구 방법(사용자 승인 시): `railway api` 로 `deploymentTriggerCreate(input:{projectId, environmentId:"0d0b6960-1826-4ff5-a737-97c03907686b", serviceId, provider:"github", repository:"tjddyd55-crypto/global_audition", branch:"main", checkSuites:true, rootDirectory:"backend"|"frontend/web"})`. 또는 대시보드 Settings → Source에서 브랜치를 다시 연결. 다시 켤 때는 checkSuites:true(CI 대기)를 권장한다.

### GitHub main 보호 (ruleset `main-protection`, id 28323804)
공개 저장소라 무료 플랜에서 ruleset을 쓸 수 있다(결제 없음).
- 대상: `refs/heads/main`. enforcement: active. **bypass_actors: 없음**(관리자·에이전트도 우회 불가, `current_user_can_bypass: never`).
- 규칙: 삭제 금지(`deletion`), 강제 push 금지(`non_fast_forward`), PR 필수(`pull_request`, 승인 0명: 1인 저장소라 1명 이상이면 영구 차단), 필수 검사 `release-gate`(GitHub Actions 앱 15368로 고정, strict false).
- PR 필수 규칙 때문에 main 직접 push는 거부된다. 병합 방식은 merge/squash/rebase 모두 허용.
- develop: 보호 규칙 없음(변경 전과 동일).
- 실제 거부 확인(main에는 push하지 않음): 같은 규칙의 임시 ruleset을 `refs/heads/ruleset-probe/**`에 걸고 임시 브랜치로 시험 → 일반 push, 강제 push, 삭제 모두 `push declined due to repository rule violations`("Required status check \"release-gate\" is expected"). 시험 후 임시 ruleset과 브랜치를 삭제했다. 적용 규칙은 `GET /repos/…/rules/branches/main`으로 확인했다.

### 필수 검사 설계 (경로 필터 문제)
`backend-tests`·`frontend-checks`는 `paths` 필터가 있어서, 필수 검사로 걸면 해당 경로를 건드리지 않는 PR은 검사가 생성되지 않아 영구 대기한다. 그래서 `.github/workflows/main-release-gate.yml`을 추가했다.
- main 대상 PR에서 **항상** 실행된다. 두 워크플로를 `workflow_call`로 경로 필터 없이 호출하고, 결과를 `release-gate` 한 개 검사로 모은다(backend verify + web lint/tsc/jest/build + mobile tsc/jest).
- develop 대상 PR에서는 `ci/` 브랜치일 때만 실행된다(일반 개발 PR에는 영향 없음).
- 이 워크플로는 develop에 먼저 병합되고, 출시 PR(develop → main)에 포함되어 그 PR에서 바로 실행된다.

## 7. 결제
| 공급자 | 상태 | 근거 |
| --- | --- | --- |
| MOCK | **FAIL** | Prod에서 가드 미작동 + 관리자 environment 변경 우회(CODEX_HANDOFF P0-B) |
| Toss 국내 | BLOCKED | DB 기본값 NOT_CONFIGURED/TEST. Gmail에 토스 가맹점 계약·심사 메일 없음(소비자 영수증만) |
| Toss 해외 | BLOCKED | APPROVAL_PENDING 기본값, 승인 증빙 없음 |
| PayPal | FAIL(코드) → 첫 출시 포함 결정, P1 | Gmail에는 개인 PayPal 계정 메일만, 비즈니스/개발자 계정 증빙 없음 |
| LIVE 실행 | 차단 유지 | `PaymentEnvironmentGuard.liveExecutionAllowed()` 항상 false |

### 사용자에게 필요한 것 — 토스페이먼츠 (값은 채팅에 보내지 말고 Railway/관리자 화면에 직접 입력)
1. 가맹점 계약 여부와 상호(올인원솔루션)·사업자번호로 등록된 상점 존재 여부, 심사 상태(카드사 심사 완료 여부)
2. MID(상점 ID) — 비밀 아님, 확인용
3. 결제위젯/API 개별 연동 중 사용 방식, TEST 클라이언트 키·시크릿 키(Dev용), LIVE 키 발급 여부(입력은 LIVE 승인 시점에)
4. 해외 카드(Visa/Master 해외 발급) 결제 허용 여부, USD 등 외화 결제(해외결제/다통화) 계약 여부 — 미계약이면 첫 출시 해외 결제는 PayPal만
5. 웹훅 URL 등록 가능 여부(운영 도메인 필요), 환불·부분취소 정책, 정산 주기·수수료
6. 판매 상품 심사용 자료: 서비스 소개, 이용약관·환불정책 URL(본 PR 초안 → 확정·게시 필요), 통신판매업 신고번호

### 사용자에게 필요한 것 — PayPal
1. **PayPal 비즈니스 계정**(현재 확인된 건 개인 계정). 사업자(올인원솔루션) 명의 전환/신규 개설 여부
2. developer.paypal.com 로그인 → Sandbox 앱 생성: Client ID / Secret (Dev Railway 또는 관리자 화면에 직접 입력), Sandbox 테스트 구매자 계정
3. Sandbox 웹훅 등록 → Webhook ID (Dev URL: `https://frontend-develop-3d3e.up.railway.app/api/payments/webhooks/PAYPAL` — 경로는 P1 구현 후 확정)
4. LIVE: 비즈니스 계정 인증(본인·사업자·은행 계좌) 완료 여부, LIVE 앱 자격, 운영 도메인 웹훅 — LIVE 활성화는 최종 승인 후
5. 결정: 판매 통화(USD), 대상 국가, 환불 정책(전액/부분), PayPal 수수료 부담 주체

## 7-1. Google Play Console (사용자 로그인 필요)
확인된 것: 개발자 계정 '올인원솔루션'(2026-11-27 조직 계정 전환·결제 프로필 연결 메일), ONE FC 앱 운영 이력. GA 앱 관련 메일 없음. 앱 생성 안 함.
사용자가 로그인해서 확인할 것: ① `com.globalaudition.app` 앱 존재 여부 ② 존재 시 앱 서명(Play App Signing) **SHA-256**과 업로드 키 SHA-256 ③ 최신 versionCode·트랙별 상태 ④ 내부 테스트 트랙 테스터 목록 ⑤ 조직 계정 전환에 따른 신규 앱의 비공개 테스트 요건(개인 계정이었다면 12명·14일 요건 — 조직 계정은 적용 여부 콘솔에서 확인) ⑥ 데이터 보안 양식·콘텐츠 등급·타깃 연령(미성년자 포함 → 가족 정책 해당 여부) ⑦ 대상 API 수준 요건. AAB 요건: 서명된 AAB, Play App Signing 등록, 최신 targetSdk.

## 8. Google 번역
현재 설정(코드 기본값, `application.yml`): Google NMT 단가 추정 US$20/100만 자, 큐 사용, 시도 3회, 사용자 30건/시간·기획사 200건/시간·전체 2,000건/시간, 비용 한도 사용자 일 $5·월 $50, 기획사 일 $20·월 $200, 전체 일 $100·월 $1,000, **전체 월 과금 문자 2,000,000자 상한**(실질 최대 약 US$30~40/월). 공급자·키는 DB `platform_translation_settings` + 관리자 화면(신규 Prod DB엔 키 없음). Prod Backend에 번역 env 없음. Dev 프로젝트·키는 건드리지 않음.

시뮬레이션(가정: 공고 1건 원문 2,000자 × 7개 언어 × 수정 1.3배 + 공고 부가텍스트 3,000자, 월 활성 회원의 20%가 소개·영상제목 등 600자 작성 → 평균 3개 언어로 번역, Google 무료 50만 자/월 차감):
| 월 활성 회원 | 월 신규 공고 | 문자 수 | 예상 비용 |
| --- | --- | --- | --- |
| 1,000 | 30 | 약 100만 자 | 약 US$10 |
| 10,000 | 200 | 약 784만 자 | 약 US$147 |
| 50,000 | 800 | 약 3,496만 자 | 약 US$689 |
권장(미적용): 첫 출시 GCP 예산 **US$50/월**(알림 50·90·100%), 앱 전체 월 문자 상한은 현재 200만 자 유지(약 $30). 회원 1만 명 수준 도달 시 상한 800만 자·예산 $200로 상향 검토. 예산 알림은 차단이 아니므로 앱 상한이 실제 차단 장치. Prod용 GCP 프로젝트·서비스 계정 분리는 사용자 로그인 필요.

## 9. Bilibili
bilibili 사용자 약관(국제판) 4.3: 별도 규정이 없으면 비상업적 목적에 한함. 공식 외부 플레이어 문서는 임베드 방법만 제공. → 상업 이용은 서면 확인 필요. 문의 초안: `docs/agent/bilibili-inquiry-draft.md`(중·영, **미발송**, 수신 bd@bilibili.com). 허가 전 Production 비공개용 기능 플래그는 Codex P2-B. Dev 기능 유지. BLOCKED(사용자 검토·발송 승인).

## 10. 운영 정책 자료
기존 자료: 저장소·웹에 약관·개인정보 페이지 없음. 운영사 사이트(allinone-site)에 사업자 정보(상호 올인원솔루션, 대표 박성용, 사업자등록번호 232-51-00991, 주소, 이메일)와 다른 서비스용 약관 링크만 있음. 국가별 미성년자 기준은 DB에 "Dev 기본값"으로만 존재.
초안 작성: `docs/policies/` 10종(한국어, **법률 검토 전 초안**, 미확정 항목은 `[사용자 검토]`). 게시·확정은 사용자/법률 검토 후.

## 11. 중국 본토
본토 회선 없음 → NOT TESTED. 기존 국가 출시와 분리.

## 사용자 로그인/승인이 필요한 항목
1. ~~Prod 자동 배포 차단~~ → 적용 완료(§6-1, t185u)
2. 운영 도메인 결정(구매 이력 없음)
3. Prod Firebase 프로젝트 생성 승인(Spark 무료)
4. Google Play Console 로그인 확인(§7-1)
5. 토스 가맹점 자료(§7)
6. ~~PayPal 비즈니스 계정·Sandbox 자격~~ → **보류**(t188u: PayPal 직접 연동 DEFERRED, 요청하지 않음). 대신 토스 해외 결제 심사 상태·MID 확인
7. Google Cloud Prod 번역 프로젝트·예산(월 $50은 검토안, 금액 사용자 결정)
8. R2 `global-audition-prod` 생성·전용 토큰 발급 승인(§3)
9. Bilibili 문의 초안 검토·발송 승인
10. 정책 초안 10종 검토·법률 검토·게시(t188u 반영본, 미성년자 비교 `docs/policies/minor-policy-review.md`)
14. 결제·정책 결정: 크레딧 패키지(5/10/20/50 예시는 검토안)·국가별 지원비·포인트 적립량·환불 세부·정산 비율 계약(기본 60/40)·미성년자 국가별 기준
11. Production 초기 관리자 `BOOTSTRAP_SUPER_ADMIN_EMAIL`·`BOOTSTRAP_SUPER_ADMIN_PASSWORD`(12자 이상)를 Railway Prod Backend 비밀 변수로 직접 입력(P0 구현 완료, 정식 전환 직전)
12. 국가별 미성년자 연령 기준 확정(현재 Dev 기본값)
13. 볼륨 2개는 보존(삭제 안 함)
