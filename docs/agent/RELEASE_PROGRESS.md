# RELEASE_PROGRESS — 정식 출시 준비 진행 기록

담당: Grok Bot(총괄) · Codex(코드). 상태 라벨: PASS / PARTIAL / IN PROGRESS / WAITING FOR CODEX / BLOCKED / NOT TESTED / FAIL.
비밀값(비밀번호·키·토큰·접속 URL)은 이 문서에 기록하지 않는다.

## 2026-11-29 (KST) — Phase 0~3 (Grok Bot)

### 기준 상태
| 항목 | 값 |
| --- | --- |
| develop | `6b7994e7f08c67e408f807f7c3fee0128f4a24be` (PR #180 병합) |
| main | `a714ba9a1ec77ec454bd2c501cd3e0e859bcb33e` |
| develop − main | 265 커밋 앞섬 |
| 최신 Flyway | V83 (`V83__localize_development_vote_demo_titles.sql`), main은 V37 |
| 열린 PR | 2026-10 Cursor 초안 PR #57~#66 (10건, 모두 DRAFT·오래됨) 외 활성 PR 없음 |
| Codex 작업 폴더 | 사용자 PC `C:\Users\tjddy\Documents\ChatGPT\오디션 플랫폼\global_audition` — develop `6b7994e`, 미커밋 변경 0건 |
| Codex 보조 폴더 | `...\오디션 플랫폼\global_audition-points` (`feat/activity-points`, 미커밋 0건, V79로 이미 병합된 이전 작업) |
| 기타 PC 클론 | `C:\workspace\global_audition`(main 3aaf471, 미추적 artifacts/ 등), `C:\workspace\ga-develop`(worktree, develop 3910f24) — 둘 다 Codex 최신 작업 아님 |
| Codex 마지막 세션 | 2026-11-28 22:51 KST 종료(`rollout-2026-11-25T20-13-18-…jsonl`). 사용량 재설정 시각은 확인 불가 |
| Codex 최신 보고서 | PC `...\오디션 플랫폼\검증결과\global-audition-production-cutover-preparation.md` (2026-11-28, 결론 NO-GO) 외 release-readiness / final-stability |

### Production DB 재구축 (승인: 사용자 t183u)
| 단계 | 결과 |
| --- | --- |
| 대상 확인 | 프로젝트 `4b305b3c-…` global_audition, Production env `0d0b6960-1826-4ff5-a737-97c03907686b`, Postgres `8ac65e0a-…` (이미지 `postgres-ssl:17`), Backend `33be58b8-…`, frontend `4858cd4c-…` — PASS |
| Dev env ID | 실제 값은 `8889f456-82c6-4525-9f92-8a6933a69224`. 지시문의 `…-82c2-…`는 오타 |
| 볼륨 | `postgres-volume-vCbW` = `1c8ff221-5bad-47b9-84fe-d6e495fd59d9` (Prod 5,000MB, Prod Postgres에 마운트) · `postgres-volume` = `ed4be631-e611-4b08-ae49-fbd2568debfb` (Prod 500MB, 분리) |
| 볼륨 소유 관계 | **두 볼륨 ID가 Development 환경에도 존재**(Railway 볼륨은 프로젝트 단위, 환경별 인스턴스). Dev Postgres도 `1c8ff221`에 마운트, Dev에는 `ed4be631` 5,000MB 분리 인스턴스가 있음 → "GA Production 전용"이 명확하지 않아 **볼륨 삭제는 하지 않음(BLOCKED)** |
| Backend/Frontend | Prod 배포 모두 REMOVED(2026-11-10 이후 미실행) — 기동 안 함 |
| 기존 데이터 | Prod Postgres를 기존 배포 `c4d9497c`로 재기동 → PostgreSQL 17.12, 기존 `railway` DB: Flyway V37, 테이블 31, users 9, auditions 2, 약 10MB |
| 초기화 방식 | 볼륨 삭제 대신 **논리 초기화**: `DROP DATABASE railway WITH (FORCE)` → `CREATE DATABASE railway OWNER postgres`. 비기본 롤 없음(postgres만) — PASS |
| 기동 | 배포 `8bfe1806-7b6e-441a-a793-ca93f66692c4` SUCCESS, PG 17.12(메이저 유지) — PASS |
| PGDATA/마운트 | `/var/lib/postgresql/data/pgdata`, 볼륨 `/var/lib/postgresql/data` ext4 4.6G — PASS |
| 영구 저장 | 마커 테이블 작성 → 서비스 재시작(postmaster 05:15→05:36 UTC) → 마커 유지 확인 → 마커 삭제, public 테이블 0 — PASS |
| 공개 TCP | Prod 프록시 `a63b9d15-…`(crossover.proxy.rlwy.net) **삭제**, 재조회 0건 — PASS. (Dev 프록시는 변경 안 함) |
| 사설망 | Prod Backend의 `DATABASE_URL`/`SPRING_DATASOURCE_*`가 Prod Postgres(`postgres.railway.internal`, Prod 전용 비밀번호)와 일치(해시 비교) — PASS |
| 앱 스키마 | **적용 안 함**(최종 후보 확정 후 적용) |
| Development 보존 | Dev 환경 재조회 결과 서비스·볼륨·배포 ID 변경 없음(전후 동일) — PASS |

주의: Prod Backend/frontend 소스는 `main` 브랜치 자동 배포다. main 병합 시 Prod Backend가 기동되어 빈 Prod DB에 V1~최신 Flyway가 바로 실행된다(Phase 8에서만 허용).

### Flyway 신규 설치 리허설 (박스 로컬 PG 17.12, 일회용)
- develop `6b7994e` jar, `RAILWAY_ENVIRONMENT=production` 유사 환경, 프로필 없음(실제 Railway와 동일).
- V1→V83 **83건 성공, 실패 0**, `Successfully validated 83 migrations`, 앱 기동·`/api/health` 200 — PASS
- 재기동: `Schema "public" is up to date`, 데이터 행 수 동일(멱등) — PASS
- 테이블 102 · 인덱스 245 · UNIQUE 27 · CHECK 123
- V43: `credit_packages.price >= 1`, `payment_orders.amount >= 1`, bigint. 기본 패키지/주문 0건이라 위반 0 — PASS
- 데모/QA 데이터: auditions 0, audition_translations 0 (V78/V83은 대상 행이 없어 무동작) — PASS
- 생성되는 기본 데이터: users 1(V17 SUPER_ADMIN), countries KH·UZ, tags 5, point_policies 9, credit_policies 2, payment_provider_configs 10, payment_country_methods 9, settlement/translation/fee/payment settings 각 1
- **FAIL (출시 차단)**:
  1. V17이 `superadmin@audition.local` SUPER_ADMIN을 ACTIVE로 생성하며, 초기 비밀번호가 공개 저장소의 마이그레이션 주석에 있다. `SuperAdminBootstrapRunner`는 development에서만 동작해 Production에서 교체 수단이 없다.
  2. MOCK 결제 공급자가 enabled/CONNECTED, KR·PH·JP·US MOCK 결제수단 enabled로 생성된다. `PaymentEnvironmentGuard.mockAllowed()`는 Spring 프로필 `prod/production`일 때만 false인데, Railway는 프로필을 쓰지 않으므로(`application-production.yml` 사용 중지) **Production에서도 MOCK 크레딧 지급이 허용**된다(정적 분석).
- 참고: `spring.flyway.repair-on-migrate: true` — 운영 전환 시 실패 이력을 자동 repair하므로 Production에서 비활성 검토.

## 2026-11-29 (KST) — 후속 준비 t184u (Grok Bot)

| 항목 | 상태 | 내용 |
| --- | --- | --- |
| Production DB | PASS | 재초기화하지 않음. 빈 `railway` DB 유지, 볼륨 2개 보존 |
| 기본 관리자(V17) | FAIL → WAITING FOR CODEX | 재현·수정 설계(V84 신규 마이그레이션, Prod 비밀 변수 기반 1회 생성) = CODEX_HANDOFF P0-A |
| MOCK 결제 | FAIL → WAITING FOR CODEX | 추가 발견: 관리자 API로 MOCK 공급자 environment를 TEST로 바꾸면 환경 문자열 검사 우회 → 어댑터 코드 기준 중앙 차단 설계(P0-B) |
| Prod 자동 배포 | 주의 | Prod Backend/frontend가 main 자동 배포(CI 대기 없음), main 보호 규칙 없음. 차단안 A(자동 배포 해제)+D(main 보호) 권장, **변경 안 함** |
| 도메인 | BLOCKED | GA 도메인 구매 이력 없음(읽기 전용) |
| Firebase Prod | BLOCKED | 분리 계획만 작성, 생성 안 함 |
| Play Console | BLOCKED | 로그인 필요 항목 정리, 앱 생성 안 함 |
| Toss/PayPal | BLOCKED | 사용자 제공 자료 목록 정리 |
| 번역 | PARTIAL | 1천/1만/5만 사용자 시뮬레이션(약 $10/$147/$689 월), 예산 $50 권장, 미설정 |
| R2 | BLOCKED | platform-assets는 다른 프로젝트 공용 → GA 전용 버킷 제안, 삭제 없음 |
| Bilibili | BLOCKED | 문의 초안 `docs/agent/bilibili-inquiry-draft.md`(미발송), Prod 플래그 P2-B |
| 정책 | PARTIAL | `docs/policies/` 10종 초안, **법률 검토 전** |
| Codex | 사용량 제한 | 재설정 시각 확인 불가, 반복 요청 안 함 |

판정: **NO-GO** (P0 미해결, 외부 승인·자격 대기).

## 2026-11-29 (KST) — Prod 자동 배포 OFF · main 보호 (승인 t185u)
| 항목 | 상태 | 내용 |
| --- | --- | --- |
| Railway Prod 트리거 | PASS | Backend `43b8cc6e-…`, frontend `5344ff0a-…` (main) 삭제 → 0건. 배포 없음. 복구 정보는 PRODUCTION_READINESS §6-1 |
| Railway Dev 트리거 | PASS | `7f6a82f0-…`, `b5ab1a9d-…` (develop) 전후 동일 |
| main ruleset | PASS | `main-protection` id 28323804: deletion, non_fast_forward, pull_request(승인 0), required_status_checks `release-gate`; bypass 없음 |
| develop | PASS | 규칙 없음(변경 전과 동일) |
| release-gate 워크플로 | 이번 PR | 경로 필터 우회용 집계 검사 |
| 플랜 제한 | 없음 | 공개 저장소라 ruleset 무료 |

## 2026-11-30 (KST) — P0 보안 수정 완료 (Grok Bot, 승인 t186u)
| 항목 | 상태 | 내용 |
| --- | --- | --- |
| P0-A 기본 관리자 | PASS | PR #184: V84 시드 관리자 비활성화, V85 회전 상태, 운영 부트스트랩(비밀 변수 1회 생성·재기동 무변경·회전 ID로만 교체·자동 승격/회수 없음·관리자 없으면 ERROR) |
| P0-B MOCK 결제 | PASS | fail-closed 가드(`APP_PAYMENT_MOCK_ALLOWED`+환경 허용 목록, production 항상 차단), 어댑터 기준 중앙 차단, TEST 우회 차단, 크레딧 지급 최종 방어, 사용자 콜백 MOCK 전용(실제 PG 주문 위조 PAID 경로 추가 차단) |
| 테스트 2.3 (14건) | PASS | CI unit 372 / IT 144(skip 1). 신규 IT 3종 + 단위 테스트 |
| CI / 병합 | PASS | PR #184 → develop `36aecaa` |
| Dev 배포 | PASS | Backend `93405ae2-7f41-4d22-b228-4a2230431464`, frontend `98b3a475-2385-4641-9b7d-213275b3a635` SUCCESS. Flyway v85 적용, Dev 부트스트랩 정상 |
| Dev 실측 | PASS | health 200, 시드 계정 공개 비밀번호 로그인 401, 신규 테스트 지원자로 MOCK 결제수단 노출 → 주문 READY → 승인 PAID → 잔액 10. 테스트 계정 `@p0check.test` 2개 Dev에 남음 |
| 빈 DB 운영 재현 | PASS | 박스 일회용 PG17 + develop jar, `RAILWAY_ENVIRONMENT_NAME=production`, `APP_PAYMENT_MOCK_ALLOWED=true`: V1→V85, 시드 SUSPENDED/APPLICANT, 활성 관리자 0 → ERROR 로그, 비밀 변수로 생성 후 로그인 200, 다른 비밀번호로 재기동해도 원래 비밀번호 200·관리 계정 1개. DB 삭제함 |
| Railway 변수 | 변경 | Dev Backend `APP_PAYMENT_MOCK_ALLOWED=true`만 추가. Prod 변경 없음 |
| P1/P2/P2-B | WAITING FOR CODEX | 외부 자격 없이 견고하게 끝낼 수 있는 범위가 작아 문서화(CODEX_HANDOFF) |

## 2026-11-30 (KST) — t188u 정책·결제 구조, t189u 개발 도구 변경 반영 (Grok Bot, 문서만)
| 항목 | 상태 | 내용 |
| --- | --- | --- |
| 정책 초안 10종 | PARTIAL | t188u 반영: 1 USD = 1 Credit, 환전·양도 불가, 패키지 관리자 설정(5/10/20/50 = 검토안), 유료/무료 크레딧·포인트 구분, 국가별 지원비, 포인트 관리자 토글·유효기간 없음·부정 회수 감사 기록, 정산 본사 60%/파트너 40%(기존 기획 기본안, 계약별), 공고 기획사 국가 귀속, 사용된 유료 크레딧만, 월 정산. PayPal 직접 문구 → 토스 통합 결제. 표시 규칙: 기존 확정 / 기존 기획 기본안 / 신규 검토안 / 사용자 검토. 법률 검토 전 |
| 미성년자 구현 비교 | PASS(검토) | `docs/policies/minor-policy-review.md`: 하한 연령 없음, 미성년 영상 공개 범위 제한 미구현, 미성년 결제 취소 절차 없음, KR 외 값 미확정 |
| 토스 문의 초안 | PASS(초안) | `docs/agent/toss-inquiry-draft.md` 미발송. Gmail에 가맹 심사 메일 없음 |
| PayPal 직접 | DEFERRED | 토스 해외 계약 범위 확인 대기 |
| 담당 전환 | PASS | WAITING FOR CODEX → Cursor. Codex 보조 전용. 우선순위 P0~P8 |
| 운영 준비 보고 | PASS(보고) | R2 Prod 버킷 없음(생성 안 함, 예상 월 $0), Firebase Spark 계획, 번역 비용 제한 방법, 도메인 없음·Railway SSL 정상, Play 필요 항목 → PRODUCTION_READINESS §0 |

### 2026-11-30 21시대 KST — t188u 원문 대조 보정 (문서만)
- 04/03/05 환불·취소: PART 6 문구로 교체(법률상 권리 비제한, 기간·일부 사용·수수료는 최종 정책에서 확정, 기획사 취소 시 크레딧→크레딧·포인트→포인트·원장 기준 출처 구분, 단순 불합격 자동 반환 없음, 정산 조정·중복 환불 방지·감사 로그, 원장 임의 수정 금지). 기존 "7일 전액 청약철회" 검토안 삭제.
- 06/미성년자 비교: PART 7 — 개인정보 동의 연령과 유료 결제 법정대리인 동의 기준은 별개. 현재 구현은 결제 기준이 동의 연령에 묶여 있음(차이로 보고, 임의 확정 안 함).
- 토스 문의 초안: §41 본문·7개 항목 원문 + §40 확인 목록으로 교체(미발송).
