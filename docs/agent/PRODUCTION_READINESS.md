# PRODUCTION_READINESS — 운영 환경 점검 (읽기 전용)

마지막 갱신: 2026-12-01 01시대 KST (Grok Bot, t193u 반영). 비밀값은 기록하지 않는다(이름·일치 여부만).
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

## 0-3. t193u 결과 (2026-12-01 KST · develop `dd68e14`, Flyway V86)

### R2
- 계정 전체 무료 사용량: **측정 불가(재시도).** Cloudflare 커넥터에 R2 분석 기능 없음, `Cloudflare-observability` 커넥터는 인증 필요(needsAuth)이며 Workers 관측용, 박스에 API 토큰·wrangler 로그인 없음. 초과 증거도 없음.
- 생성: **`global-audition-prod-private`**(2026-12-01 01:22 KST, Standard, ENAM, 비공개, r2.dev·커스텀 도메인 없음). 빈 버킷이라 저장 비용 0, 생성은 Class A 1건.
- 역할·토큰·Railway 변수: `docs/ops/r2-buckets.md`. 코드가 자격 증명 한 쌍으로 두 버킷을 쓰므로 현재는 **두 버킷에만 걸린 토큰 1개**. Production에서 `R2_PRIVATE_BUCKET` 미설정 시 계약서가 공개 버킷으로 폴백 → fail-closed 보완 필요(Cursor).

### Google 번역 무료 제공량
- 공식 근거: Google Cloud Free Tier 문서 "monthly usage limits that are calculated **per billing account**"(https://cloud.google.com/free/docs/free-cloud-features), 번역 요금표 "First 500,000 characters per month — Free (applied as $10 credit every month)", "Credit usage applies collectively to both Basic and Advanced … does not roll over"(https://cloud.google.com/translate/pricing). → 무료 50만 자는 **결제 계정 단위**로, 같은 결제 계정의 모든 프로젝트가 **공유**.
- 다른 프로젝트 사용 여부: **확인 불가.** 박스에 gcloud·GCP 결제 조회 권한 없음, Firebase 커넥터는 결제·API 사용량을 보여주지 않음(Firebase 프로젝트 4개: f-ranking-app, global-audition-dev-512607, jjoin-506406, one-fc-578f9 + 신규 global-audition-prod). Dev GA 번역이 같은 결제 계정이면 무료분을 Dev가 먼저 쓸 수 있음.
- 재계산: 무료분 없음 가정 → $50 = **2,500,000자/월**. 31일 기준 일 80,000자(2,480,000자). 무료분 전부 사용 가능 → 3,000,000자/월($50), 일 100,000자.
- 권장 운영 상한(무료분 공유가 확인될 때까지): **월 2,500,000자 · 일 80,000자** + GCP API 할당량 일 80,000자. 무료분이 GA Prod 전용으로 확인되면 월 3,000,000 · 일 100,000으로 상향.
- GCP 설정 변경 없음.

### Cursor Bugbot 자동 실행
- 저장소: `.cursor/BUGBOT.md` 등 Bugbot 설정 파일 **없음**.
- 실제 실행 기록(GitHub check run "Cursor Bugbot", 앱 `cursor`): #196(2026-11-30 22:03 KST) 실행·success, #197(Grok 문서 PR, 2026-12-01 00:49 KST) **자동 실행**·success(수동 요청 없음). #198·#199(Cursor 에이전트 PR, 00:59·01:04 KST)에는 Bugbot check **없음**.
- 판단: 최소 #197 시점까지 **PR 생성 시 자동 실행**이 켜져 있었음(정책 "기본 수동"과 불일치). #198·#199에 없는 이유(설정 변경·에이전트 PR 제외·한도)는 대시보드 없이 확인 불가.
- 대시보드 확인 절차(사용자 로그인): cursor.com → Dashboard → **Bugbot**(또는 Integrations → GitHub) → 저장소 `tjddyd55-crypto/global_audition` 설정에서 자동 실행(“Run on all PRs”/“Automatically review PRs”)을 끄고 수동(PR 댓글 `bugbot run` 등 멘션 시에만)으로 설정, 효과 수준 Low/Default, Autofix 끔. 같은 화면에서 저장소별 사용량도 확인.

## 0-2. t191u 실행 결과 (2026-12-01 KST · develop `ee48a28`)

### R2 — PARTIAL (버킷 생성 완료 · 토큰은 대시보드 필요)
- 계정 전체 무료 사용량: **측정 불가.** 연결된 Cloudflare 커넥터에는 R2 분석(GraphQL `r2StorageAdaptiveGroups`/`r2OperationsAdaptiveGroups`) 기능이 없고, 박스에 Cloudflare API 토큰도 없음 → 대시보드 R2 Overview에서 사용자 확인 필요.
- 생성 판단: 빈 비공개 버킷은 저장량 0. 생성은 Class A 작업 1건(월 100만 건 무료, 초과 시에도 $0.0000045)이라 사실상 추가 요금 없음. 사용자 승인(t191u)에 따라 **`global-audition-prod` 생성**(2026-12-01 00:46 KST, Standard, 위치 자동 배정 ENAM=북미 동부, 기본 jurisdiction). r2.dev 공개 URL·커스텀 도메인 **미설정(비공개)**. 다른 버킷·Dev 버킷 변경 없음. 참고: 위치는 생성 후 변경 불가(이미지 지연이 문제되면 운영 도메인 확정 시 CDN 캐시로 보완).
- 버킷 전용 토큰: 커넥터에 토큰 발급 기능 없음 → **사용자 대시보드 작업**: Cloudflare → R2 → *Manage R2 API Tokens* → *Create API token* → 권한 **Object Read & Write** → *Apply to specific buckets only* → `global-audition-prod` → TTL 선택 → 생성 후 Access Key ID / Secret Access Key를 Railway Prod Backend에 직접 입력(또는 박스 `/workspace/secrets/`에 600 권한으로 저장 후 Grok 입력).
- Railway Prod Backend 값 체크리스트(아직 설정 안 함): `R2_ENDPOINT`=`https://<계정ID>.r2.cloudflarestorage.com` · `R2_BUCKET`=`global-audition-prod` · `R2_ACCESS_KEY` · `R2_SECRET_KEY` · `R2_PUBLIC_URL`(공개 이미지용, 아래 차이 해결 후).
- 코드 점검(비공개 파일): 계약서는 `contracts/{계약ID}/{파일ID}` 키, 접근 권한 확인(`requireReadable`) 후 **5분 서명 GET 링크**로만 제공 → 적합. 이미지 업로드는 Backend 경유(`audition/`, `profile/`, `thumbnail/` + `m/`·`t/` 파생본)이며 **`R2_PUBLIC_URL` 공개 주소로 제공**됨.
- **차이(Cursor 작업 필요)**: 공개 이미지와 비공개 계약서가 **같은 버킷**을 씀. 이미지를 보이게 하려면 버킷 공개 접근(커스텀 도메인)이 필요한데, 그러면 키를 아는 사람은 `contracts/`도 받을 수 있음. 해결안: ① 계약서 전용 비공개 버킷 변수 분리(`R2_PRIVATE_BUCKET` 등, 권장) ② 공개 호스트 WAF 규칙으로 `/contracts/*` 차단(무료) ③ 이미지도 Backend 프록시/서명 URL. 해결 전에는 버킷을 공개하지 않음 → Prod 이미지 표시 불가 상태.

### Firebase — PASS (생성) / Expo 분리 — BLOCKED (사용자 Expo 로그인 필요)
- 생성: 프로젝트 **`global-audition-prod`**(표시 이름 "GLOBAL AUDITION", 프로젝트 번호 731208106006), 결제 계정 미연결 = **Spark(무료)**. Android 앱 **`1:731208106006:android:d0395640296a31e8227537`**, 패키지 `com.globalaudition.app`. SHA 미등록(Play 보류, 서명 SHA는 필요 시 추가).
- `google-services.json`: 박스 **`/workspace/secrets/global-audition-prod-google-services.json`**(600). 저장소에 넣지 않음.
- Dev 프로젝트 `global-audition-dev-512607`·앱 `…c64f475b93beb5e8f6955d` 변경 없음(재확인).
- 운영 EAS 프로젝트 분리 계획(빌드 안 함, Cursor 코드 작업 + 사용자 Expo 로그인):
  1. 사용자가 expo.dev에서 같은 계정(owner)으로 새 프로젝트 생성(예: slug `global-audition-prod`) → 프로젝트 ID 확보. 박스는 Expo 미로그인(`eas whoami` = Not logged in).
  2. `app.config.ts`: `EAS_BUILD_PROFILE`이 `production`/`production-apk`이면 `extra.eas.projectId`·`updates.url`(`https://u.expo.dev/<prod ID>`)·`slug`·`owner`를 env(`EXPO_PROD_PROJECT_ID` 등)에서 읽고, 그 외 프로필은 현재 값(`8cde4c16-2ac2-4014-990a-a59048d77496`) 유지. `android.package`, 서명 키, `runtimeVersion` 정책은 그대로.
  3. 두 프로젝트에 각각 자격 정보: Dev 프로젝트 FCM V1 키 = Dev Firebase 서비스 계정(현행 유지), Prod 프로젝트 FCM V1 키 = `global-audition-prod` 서비스 계정. Android 업로드 키스토어는 같은 키를 Prod 프로젝트에도 등록(키 교체 없음).
  4. EAS 환경변수 `GOOGLE_SERVICES_JSON`(파일): Dev 프로젝트는 기존 값, Prod 프로젝트 production 환경에 위 파일.
  5. OTA: Dev 프로젝트 `preview` 채널은 그대로, Prod 프로젝트에 `production` 채널. `eas update`는 프로필별 프로젝트로 발행 → Dev OTA 영향 없음.
  6. Backend `APP_ANDROID_PUSH_ENABLED`/`APP_ANDROID_PUSH_ACCESS_TOKEN`은 Prod 프로젝트 기준(Expo 액세스 토큰은 Prod 프로젝트 계정에서 발급).
  7. 검증: preview 빌드는 다시 만들지 않고 기존 기기에서 Dev 푸시·OTA 유지 확인, Prod는 Android 출시 재개 시.

### Google 번역 — PARTIAL (계산·점검 완료 · GCP 설정은 접근 권한 없음)
- 공식 요금(https://cloud.google.com/translate/pricing, 2026-12-01 확인): NMT 텍스트 번역 **월 50만 자 무료($10 크레딧)**, 이후 **$20/100만 자**. 문자 = 원문 문자 × 대상 언어 수.
- 계산: 일 100,000자 × 30일 = 300만 자 → (300만 − 50만) × $20/100만 = **$50.00**. 31일 달은 310만 자 → **$52** → 일 한도만으로는 $50을 약간 넘을 수 있음 → **월 300만 자 상한을 함께** 걸면 정확히 $50 이하.
- 실제 다국어 배수(코드): 공고 동기 번역 `AuditionAutoTranslationService.translateAll`은 `ContentLocales.SUPPORTED` 12개(ko, en, mn, km, uz, zh-CN, zh-TW, ja, zh, es, fr, de) − 원문 = **11개 언어**로 번역. 서비스 언어(PRIMARY)는 8개라 의도는 7개 언어. `zh`는 `normalize`에서 `zh` 그대로 남아 `zh-CN`과 **중복 번역**, es/fr/de는 서비스 언어 밖 → **비용 약 57% 낭비(버그)**.
- 처리량 예시(공고 원문 3,000자): 11개 언어 = 33,000자/건 → 일 10만 자로 **하루 약 3건**. 7개 언어로 고치면 21,000자/건 → 약 4.7건. 사용자 콘텐츠(소개·채널 등)는 열람 언어별 요청 시 번역이라 추가 소모.
- 현재 앱 한도(이미 있음): 사용자 시간당 30건·분당 10건·남용 80건, 기획사 시간당 200건, 전체 시간당 2,000건, 익명 분당 20건 / 비용 사용자 일 $5·월 $50, 기획사 일 $20·월 $200, 전체 일 $100·월 $1,000 / 전체 월 과금 문자 200만 자 / 공고 강제 번역 사용자×공고 시간당 20건(#195, `APP_TRANSLATION_QUEUE_AUDITIONFORCEJOBSPERHOUR`). 공고 동기 경로도 이제 quota·전체 합계에 포함(#195). 앱 추정 비용은 무료 50만 자를 빼지 않으므로 보수적.
- 제안(월 $50 목표, Prod env로 적용 · 기본값 변경 없음): 전체 월 문자 3,000,000(또는 시작은 현행 2,000,000 = 실비 최대 $30) · 전체 일 비용 $2(`…GLOBALDAILYCOSTMICROUSD=2000000` ≈ 10만 자) · 전체 월 비용 $60(앱 추정, 실비 ≈ $50) · 사용자 일 $0.2/월 $1 · 기획사 일 $1(≈5만 자)/월 $10 · 강제 재번역: 공고당 10분 쿨다운 + 하루 3회.
- **운영 목표(문서·슈퍼관리자 UI, V87 `platform_translation_quota_policy`)**: env 상한과 동일하게 맞춘다 — 전역 일 **100,000**자 · 전역 월 **3,000,000**자 · force 쿨다운 **600초(10분)** · 오디션 일 force **3**회. 적용값 = min(슈퍼관리자 저장값, Railway env). 운영에서 전역 0(무제한) 저장·기동 거부.
- **부족한 한도(Cursor 작업용)**:
  1. 공고 번역 대상이 11개(중복 `zh` + es/fr/de) → `ContentLocales.PRIMARY` 기준 7개로 제한.
  2. 전체 **일일 문자 수** 상한 없음(일일은 비용만) → `global-daily-billed-characters` 추가 권장.
  3. 강제 재번역: 현재 사용자×공고×시간당만 제한. **공고 단위(사용자 무관)·기획사 전체 일일 강제 횟수·쿨다운** 없음.
  4. 사용자별·기획사별 **문자 기준** 한도 없음(비용 기준만 — 단가 고정이면 동등, Google 외 공급자는 단가 0이라 무력화).
  5. 비용은 완료 후에만 집계 → 동시 요청 시 소폭 초과(사전 예약 없음).
  6. 한도 값 0 = 무제한(설정 실수 시 무제한) → Prod에서 0 금지 검증 권장.
- GCP 설정: 박스에 gcloud·GCP 결제 권한 없음, 번역 Prod 프로젝트도 미확정 → **미적용**. 사용자 절차: ① GCP 콘솔 → 결제 → 예산 및 알림 → 예산 만들기(범위: 번역 Prod 프로젝트, 금액 $50/월, 실제 50%·90%·100% + 예상 100% 알림, 수신 결제 관리자 이메일) — 알림만, 차단 아님. ② API 및 서비스 → Cloud Translation API → 할당량 → "v2 and v3 general model characters per day"를 **100,000**으로 낮춤(실제 차단) — 월 상한은 앱 한도로. ③ 번역 API 키/서비스 계정은 이 프로젝트에서만 발급, ONE FC 프로젝트 사용 금지. 모두 무료 설정.

### 운영 관리자 초기화 — PASS (문서)
- 절차: `docs/ops/prod-super-admin-bootstrap.md`(실제 값 없음).

## 0-1. 외부 운영 준비 상세 (t190u, 2026-11-30 KST · develop `7462bb4` · 리소스 생성 없음)

### R2 — PARTIAL (생성 계획 완료 · 사용량 확인은 사용자 대시보드 필요)
- 버킷 현황(읽기 전용): 계정 버킷 11개. GA는 `global-audition-dev`만 있고 `global-audition-prod`는 없음. `platform-assets`(APAC, Standard)는 조회만 함, 변경 없음.
- 무료 구간은 **버킷별이 아니라 계정 전체 합산**(Standard 저장 10GB-월, Class A 100만/월, Class B 1,000만/월, egress 무료). 다른 프로젝트 버킷(platform-assets, jci-korea-media-prod 등)과 합산되므로, **현재 사용량은 Cloudflare 대시보드 R2 Overview에서 사용자가 확인해야 함**(쓸 수 있는 연결에 사용량 조회 기능 없음). GA 초기 사용량(이미지 수백 MB~수 GB)은 소량이라 기존 합계가 10GB 미만이면 **추가 비용 $0**.
- 권한: Cloudflare 연결(MCP)로 버킷 생성은 가능. **버킷 전용 API 토큰 발급 기능은 없음** → 대시보드 R2 → Manage R2 API Tokens에서 사용자가 발급(또는 로그인 후 Grok이 진행).
- 생성 계획(승인 후):
  1. `global-audition-prod` 생성(Standard, 위치 자동/APAC, 기본 jurisdiction). 생성 무료.
  2. 토큰: 권한 **Object Read & Write**, 적용 버킷 **global-audition-prod만**, 만료는 사용자 결정. Dev 토큰과 분리.
  3. CORS: 업로드는 Backend 경유(`uploads.ts`: 브라우저 직접 PUT 금지), 계약서는 서명된 GET 링크 → **CORS 규칙 불필요**. 필요 시 GET/HEAD만 운영 Origin 허용.
  4. 공개 접근: 이미지 공개용 **커스텀 도메인 `cdn.<운영도메인>`**(도메인 확정 후, Cloudflare DNS 필요). r2.dev 공개 URL은 속도 제한이 있어 운영 비권장(임시 검증용만).
  5. 계약·개인 문서: `R2_PRIVATE_BUCKET`( `app.r2.private-bucket` ) — `ContractService`/`R2ContractStorage`가 계약 객체 전용. 미설정 시 Dev는 `R2_BUCKET` 폴백. **Prod**: `R2_PRIVATE_BUCKET` 필수·`R2_BUCKET`과 달라야 함(`R2ProductionGuards`). 접근은 기존처럼 **단기 서명 URL**(5분).
  6. Railway **Prod Backend** 변수(값 출력 금지): `R2_ENDPOINT`, `R2_BUCKET`(공개 이미지), `R2_PRIVATE_BUCKET`(계약), `R2_ACCESS_KEY`, `R2_SECRET_KEY`, `R2_PUBLIC_URL`. 레거시 `AWS_*`는 R2_* 우선.

### Firebase — PARTIAL (계획 완료 · 생성 승인 대기)
- 프로젝트(읽기 전용): `global-audition-dev-512607`(GLOBAL AUDITION Development), f-ranking-app, jjoin-506406, one-fc-578f9. Prod 프로젝트 없음.
- Dev 앱: "GLOBAL AUDITION Preview" `1:326725018856:android:c64f475b93beb5e8f6955d`, 패키지 `com.globalaudition.app`, SHA 3개. 변경 없음.
- 같은 패키지명은 서로 다른 Firebase 프로젝트에 각각 등록 가능 → Prod 프로젝트에 `com.globalaudition.app` 재등록 가능.
- Spark(무료): FCM 무료, 결제 계정 미연결 → 과금 불가. 계정당 프로젝트 생성 한도는 gcloud 없이 확인 불가(한도 초과 시 생성이 실패만 함, 비용 없음).
- 계획(승인 후): 프로젝트 ID 제안 `global-audition-prod`(사용 중이면 `global-audition-prod-<숫자>`), 표시 이름 "GLOBAL AUDITION", Analytics 끔 → Android 앱 `com.globalaudition.app` 등록 + Play 앱 서명 SHA-256·업로드 키 SHA-256 추가 → `google-services.json`을 EAS 환경변수(파일) `GOOGLE_SERVICES_JSON`의 **production** 환경에만 저장 → Prod 프로젝트 서비스 계정 키(FCM v1)를 EAS 자격(`eas credentials` → Android → FCM V1)에 업로드 → Railway Prod Backend `APP_ANDROID_PUSH_ENABLED=true`, (Expo 보안 푸시 사용 시) `APP_ANDROID_PUSH_ACCESS_TOKEN`.
- **확인 필요(설계 위험)**: EAS 프로젝트가 하나(`8cde4c16-…`)이고 preview·production이 같은 패키지를 씀. EAS의 FCM V1 키는 프로젝트 안에서 Android 패키지별로 하나라서, Prod 키를 올리면 Dev(preview) 빌드 푸시가 깨질 수 있음. 대안: ① Prod용 별도 EAS 프로젝트(패키지 동일, 설정의 projectId만 프로필별로 다르게 — Cursor 작업) ② Dev/Prod가 같은 Firebase 프로젝트 공유(분리 원칙 위배). 키 업로드 전 사용자 결정 필요.

### Google 번역 — PARTIAL (앱 한도·동기 경로 보강 · Prod env 제안)
- 한도 위치: `backend/src/main/resources/application.yml` `app.translation.queue.*` → `TranslationQueueProperties`, 검사 `ContentTranslationQuota`(접수 `check()` + 호출 직전 `reserveForProviderCall()` + 워커 `executionBlock()`).
- **동기 오디션 경로**: `translateAll`은 `ContentLocales.PRIMARY` 기준 최대 7타깃(원문 제외, zh/zh-CN 중복 없음). `content_translation_jobs`·`content_translation_attempts`에 집계되며, 공급자 호출 전 추정 문자 **원자 예약**(`reserved_billed_characters`, V86).
- **Force 제한**: 사용자×오디션 시간당(기존) + 오디션 단위 쿨다운·일 최대 + 기획사 일 force 횟수.
- **문자 상한 env**(0=무제한, Dev 기본): `APP_TRANSLATION_QUEUE_GLOBAL_DAILY_BILLED_CHARACTERS`, `APP_TRANSLATION_QUEUE_GLOBALMONTHLYBILLEDCHARACTERS`, `APP_TRANSLATION_QUEUE_USER_DAILY_BILLED_CHARACTERS`, `APP_TRANSLATION_QUEUE_USER_MONTHLY_BILLED_CHARACTERS`, `APP_TRANSLATION_QUEUE_AGENCY_DAILY_BILLED_CHARACTERS`, `APP_TRANSLATION_QUEUE_AGENCY_MONTHLY_BILLED_CHARACTERS`, `APP_TRANSLATION_QUEUE_AUDITION_FORCE_COOLDOWN_SECONDS`, `APP_TRANSLATION_QUEUE_AUDITION_FORCE_MAX_PER_DAY`, `APP_TRANSLATION_QUEUE_AGENCY_FORCE_MAX_PER_DAY`.
- **Prod 제안(월 $50 검토안, 미확정)**: 전역 월 3,000,000자·일 100,000자, 사용자 일/월 문자(비용 한도 병행 시 env로 $0.2/$1 환산), 기획사 일/월, force 쿨다운 600초·오디션 일 3회. **운영 기동**: 전역 일·월 문자 상한이 0이면 `TranslationProductionGuards`가 fail-fast.
- 동작: 한도 초과 시 429 fail-closed. Google 단가 `APP_TRANSLATION_GOOGLE_MICRO_PER_MILLION_CHARS`.
- **Cloud API 할당량**은 여전히 최종 차단층(앱 한도와 별도).
- 예산 알림 vs 사용량 제한: Cloud Billing **예산 알림은 통지만**(자동 차단 아님). **API 할당량**(Cloud Translation "Characters per day/per minute")은 넘으면 호출이 거부되는 **실제 차단**.
- 월 $50 검토안(확정 아님): 예산 $50, 알림 50%/90%/100% + 예상 100%. API 할당량 **일 100,000자**(월 약 300만 자 = 무료 50만 + 유료 250만 ≈ $50 상한). 앱 한도: 전체 월 문자 2,000,000 유지, 전체 월 비용 $1,000 → $50, 전체 일 비용 $100 → $5로 낮춤(Prod env). 위 우회 경로는 앱 한도로 못 막으므로 **API 할당량이 유일한 최종 차단** → 수정 전까지 필수.

### 운영 도메인 — PARTIAL (대부분 env 설정 가능 · 보안 버그 1건)
| 위치 | 설정 방식 | 하드코딩 |
| --- | --- | --- |
| Backend CORS | `APP_CORS_ALLOWED_ORIGINS`(추가 목록) | **`https://*.up.railway.app`, `https://*.railway.app` 상시 허용 + allowCredentials** (`AppCorsConfig`) |
| Backend 공개 URL | `app.public-base-url`(env `APP_PUBLIC_BASE_URL`, 기본 `http://localhost:8080`, `MeVaultService` 사용) | Prod에서 미설정 시 localhost 링크 → Prod 변수 필요 |
| Web | 요청 Origin 기준 + `BACKEND_PROXY_ORIGIN` | 없음 |
| 결제 리다이렉트 | 프론트에서 현재 Origin으로 생성 | 없음 |
| 이메일 링크 | 메일 발송 기능 없음 | 해당 없음 |
| Mobile API/Web | `EXPO_PUBLIC_WEB_URL`/`EXPO_PUBLIC_API_URL`/`EXPO_PUBLIC_ALLOWED_HOSTS` | `eas.json` production 값과 `app.config.ts`·`src/config/env.ts` 대체값 = `frontend-production-8613a.up.railway.app`, preview = `frontend-develop-3d3e.up.railway.app` (설정 파일 수정으로 교체) |
| App Links | `EXPO_PUBLIC_APP_LINK_HOST`, `EXPO_PUBLIC_APP_LINK_AUTO_VERIFY`; Web `ANDROID_APP_LINK_HOSTS`, `ANDROID_APP_LINK_SHA256_FINGERPRINTS`, `ANDROID_PREVIEW_APP_LINK_SHA256` | preview 호스트는 PROFILE_WEB_URLS에서 |
| 기타 | — | `scripts/dev/*.py`(Dev 도구), 테스트 파일 |
- **보안 버그(High)**: 인증 쿠키가 `SameSite=None`(기본 `APP_AUTH_COOKIE_SAMESITE=None`)이고, CORS가 모든 `*.railway.app` Origin에 자격 증명을 허용. Dev에서 읽기 전용 사전 요청(OPTIONS)으로 확인: Backend·frontend 모두 `Origin: https://attacker-probe.up.railway.app`에 `access-control-allow-origin` 그대로 반사 + `allow-credentials: true`. 누구나 Railway에 무료로 페이지를 올려 로그인한 사용자의 브라우저로 API를 호출하고 응답을 읽을 수 있음(브라우저가 서드파티 쿠키를 보내는 경우). → Cursor 수정: railway 와일드카드 제거(Dev는 env로 정확한 Origin만), Prod는 `APP_CORS_ALLOWED_ORIGINS` 정확한 목록, 같은 Origin 프록시 구조이므로 쿠키 `SameSite=Lax` 검토.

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
