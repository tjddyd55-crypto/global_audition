# CURSOR_DEV_REPORT — 정식 출시 준비 (Cursor Cloud Agent)

갱신: 2026-11-30 UTC · develop 기준 PR #194/#195 (ops 보안) · P0 PR #184 보존(재약화 없음)

## 요약

| # | 항목 | 판정 | PR | 병합 · CI |
| --- | --- | --- | --- | --- |
| 1 | P1 Toss 호환 REVIEW + contract-independent 수정 | PARTIAL (LIVE BLOCKED) | [#186](https://github.com/tjddyd55-crypto/global_audition/pull/186) | MERGED · verify PASS |
| 2 | PayPal DIRECT defer (Production 차단) | PASS (코드) | [#186](https://github.com/tjddyd55-crypto/global_audition/pull/186) | 동일 |
| 3 | P2 Android production config | PASS | [#187](https://github.com/tjddyd55-crypto/global_audition/pull/187) | MERGED · mobile/web PASS (verify path-skip) |
| 4 | P2-B Bilibili feature flag | PASS | [#188](https://github.com/tjddyd55-crypto/global_audition/pull/188) | MERGED · verify/web/mobile PASS |
| 5 | P3 fresh-DB / Flyway CI | PASS (CI) | [#189](https://github.com/tjddyd55-crypto/global_audition/pull/189) | MERGED · verify PASS (`ProductionFlywayFreshInstallIT`) |
| 6 | 크레딧/포인트/정산 분리 검토 | PASS (기존) | — | 기존 IT 유지 · #186 non-LIVE 지급 차단만 추가 |

---

## 1. P1 Toss Payments

### PR #186 (develop 반영)
- Toss **v2 웹훅** HMAC + PAID 시 결제 조회 API 재검증
- Confirm: orderId·currency·amount 교차 검증
- **Production** non-LIVE PAID 크레딧 지급 차단 · PayPal DIRECT 사용자 노출 차단

### 문서 대비 갭
| 갭 | 판정 | 필요한 것 |
| --- | --- | --- |
| LIVE 결제 실행 | BLOCKED | `liveExecutionAllowed()` + Railway LIVE 키·가맹 |
| 해외 가맹·MID | BLOCKED | 토스 계약 (DB 설정, 하드코딩 금지) |
| PayPal-via-Toss 위젯 LIVE | NOT TESTED | clientKey + 계약 |

---

## 2. PayPal DIRECT (DEFERRED)

| 항목 | 상태 |
| --- | --- |
| `PayPalAdapter` | 코드 유지 (향후 재개용) |
| Production 사용자 노출 | **차단** (`payPalUserFacingAllowed`) |
| P1 LIVE / capture / webhook | **DEFERRED** — 현재 사용자·출시 범위 **요구사항 아님** |

PayPal Sandbox·비즈니스 계정 준비는 **사용자에게 요구하지 않음** (제품 결정으로 재개 시에만).

---

## 3. P2 Android (#187)

- EAS production `EXPO_PUBLIC_*`, App Links, `GOOGLE_SERVICES_JSON` 분리
- `assetlinks.json`: SHA 미설정 시 404 (Play Console SHA 필요)

---

## 4. P2-B Bilibili (#188)

- `APP_VIDEO_BILIBILI_ENABLED` / `VideoProviderPolicy` — production 기본 OFF
- `GET /api/public/config` → `videoBilibiliEnabled`

---

## 5. P3 fresh DB / Flyway (#189)

| 항목 | 상태 |
| --- | --- |
| 시드 관리자 SUSPENDED | PASS (`SuperAdminProductionBootstrapIT` 등) |
| `SPRING_FLYWAY_REPAIR_ON_MIGRATE` | env 기반 (`application.yml` 주석) |
| **빈 Postgres V1→latest** | **`ProductionFlywayFreshInstallIT`** — CI에서 별도 DB 생성 후 전체 migrate·멱등 재실행 |
| 공유 DB 운영 전제 | `ProductionFreshInstallAssertionsIT` |

---

## 6. 크레딧 / 포인트 / 정산

검토 **PASS** — `CreditSettlementExceptionIT` 등 기존 커버리지 유지. #186에서 production TEST/MOCK 지급만 추가 차단.

---

## PR 병합 결과 (develop 대상, squash)

| PR | 상태 | 병합 커밋 (develop) | CI (최종 녹색 런) |
| --- | --- | --- | --- |
| [#186](https://github.com/tjddyd55-crypto/global_audition/pull/186) | **MERGED** | `1e6b1897` | verify PASS |
| [#187](https://github.com/tjddyd55-crypto/global_audition/pull/187) | **MERGED** | `cd1fa3ed` | mobile PASS, web PASS |
| [#188](https://github.com/tjddyd55-crypto/global_audition/pull/188) | **MERGED** | `f1733f48` | verify/web/mobile PASS |
| [#189](https://github.com/tjddyd55-crypto/global_audition/pull/189) | **MERGED** | `7be6774d` | verify PASS (rebase 후) |
| [#191](https://github.com/tjddyd55-crypto/global_audition/pull/191) | OPEN (본 PR) | — | 문서만 · backend path-skip 예상 |

**최종 develop HEAD:** `7be6774d10a44914f905cb68b04cc5348af47998` (`main` 미변경)

---

## 사용자 / 계약 결정 필요

1. 토스 가맹·MID·TEST/LIVE 키·해외 심사·웹훅 URL
2. Play App Signing SHA-256 → `ANDROID_APP_LINK_SHA256_FINGERPRINTS`
3. Prod Firebase / `GOOGLE_SERVICES_JSON` (production EAS)
4. Production `SPRING_FLYWAY_REPAIR_ON_MIGRATE=false`, `APP_VIDEO_BILIBILI_ENABLED=false` Railway 설정

(PayPal DIRECT / Sandbox는 위 목록에 **포함하지 않음** — DEFERRED.)

---

## P0 회귀

PR #184 동작 변경 없음. MOCK·시드 관리자·부트스트랩 IT 유지.

---

## Ops 보안 수정 (PRODUCTION_READINESS §0-1)

| 항목 | PR | 요약 |
| --- | --- | --- |
| CORS + 쿠키 SameSite | [#194](https://github.com/tjddyd55-crypto/global_audition/pull/194) | `*.railway.app` 제거 · `APP_CORS_ALLOWED_ORIGINS` 정확 매칭 · 기본 `APP_AUTH_COOKIE_SAMESITE=Lax` |
| 오디션 동기 번역 쿼터 | [#195](https://github.com/tjddyd55-crypto/global_audition/pull/195) | `translation-jobs` → `ContentTranslationQuota` + 전역 과금 문자·force 빈도 제한 |

**Railway Dev 변수(이름만):** `APP_CORS_ALLOWED_ORIGINS`, `APP_AUTH_COOKIE_SAMESITE`(선택, 크로스 오리진만 None), `APP_TRANSLATION_QUEUE_AUDITIONFORCEJOBSPERHOUR`(선택)