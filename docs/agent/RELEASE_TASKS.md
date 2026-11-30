# RELEASE_TASKS — 정식 출시 작업 목록

갱신: 2026-11-30 KST (t188u·t189u) · 상태: PASS / PARTIAL / IN PROGRESS / DEFERRED / BLOCKED / NOT TESTED / FAIL
역할(t189u): **Grok Bot** 총괄·검증·PR·Railway·외부 설정 / **Cursor(Composer 2.5)** 기본 개발 / **Codex** 보조(독립 코드 리뷰·복잡한 오류 분석만). 같은 파일 동시 수정 금지.
현재 Cursor 진행 중 작업 보고: `docs/agent/CURSOR_DEV_REPORT.md`(Cursor 소유).

## 우선순위 (t189u)
| P | 내용 | 담당 | 상태 |
| --- | --- | --- | --- |
| P0 | 기본 관리자·MOCK 결제 보안 수정 보호 | Grok | PASS (PR #184) — 회귀 시 재확인 |
| P1 | 토스페이먼츠 통합 결제 코드 검토 + 해외 심사 대기. **PayPal 직접 연동 DEFERRED**(Prod 비활성 유지) | Cursor / 사용자(심사) | IN PROGRESS (코드 검토) · BLOCKED (토스 해외 심사) |
| P2 | Android 운영 환경(Prod API, Firebase, FCM, HTTPS App Links, EAS 운영 빌드 설정) + Bilibili 플래그 | Cursor | IN PROGRESS · Firebase Prod/도메인은 사용자 승인 대기 |
| P3 | 신규 Prod DB 검증(전체 Flyway, 운영 기본 데이터, 관리자 보안, 테스트 데이터 차단) | Cursor(CI 고정) / Grok(재현 PASS) | IN PROGRESS |
| P4 | 운영 서버·보안(Railway, R2, 도메인, SSL, 번역, 환경변수·권한) | Grok / 사용자 | BLOCKED (승인·결정 대기, 계획 PRODUCTION_READINESS §0) |
| P5 | 전체 테스트·회귀 | Cursor + Grok | NOT TESTED |
| P6 | 운영 정책·외부 승인 | 사용자 / 법무 | PARTIAL (t188u 반영 초안) |
| P7 | 출시 후보 확정 | Grok | NOT TESTED |
| P8 | 사용자 승인 후 정식 전환 | 사용자 | NOT TESTED |

## 세부 작업

| # | 작업 | 담당 | 상태 | 비고 |
| --- | --- | --- | --- | --- |
| 0.1 | 최신 develop/main/PR/Flyway 확인 | Grok | PASS | develop 6b7994e, V83 |
| 0.2 | PC Codex 작업 상태 확인 | Grok | PASS | 미커밋 0건 |
| 0.3 | 작업 관리 문서 | Grok | PASS | docs/agent/* |
| 1.1 | Prod 환경·서비스·볼륨 대조 | Grok | PASS | 볼륨 ID Dev와 공유 확인 |
| 1.2 | Prod DB 초기화(논리) | Grok | PASS | 빈 railway DB, PG 17.12 |
| 1.3 | Prod 볼륨 `ed4be631` 삭제 | 사용자 | 보류(삭제 안 함) | 사용자 결정 t184u: 두 볼륨 보존 |
| 1.4 | 영구 저장·사설망·공개 TCP 제거 | Grok | PASS | |
| 1.5 | Dev 보존 확인 | Grok | PASS | 전후 동일 |
| 1.6 | Flyway V1→V83 신규 설치 리허설 | Grok | PASS | 83건, validate, 멱등 |
| 1.7 | 신규 설치 기본 데이터 안전성 | Grok | PASS | P0 PR #184 (V84/V85) |
| 2.1 | Railway Prod 설정 점검 | Grok | PARTIAL | Prod 자동 배포 OFF, main ruleset 적용(t185u). healthcheck·리소스 제한은 P4 |
| 2.2 | R2 버킷 | Grok/사용자 | BLOCKED | platform-assets는 다른 프로젝트 공용 → `global-audition-prod` 신규 제안(승인 필요) |
| 2.3 | Firebase Prod | 사용자 | BLOCKED | 분리 계획 작성(Spark 무료), 생성 승인 필요 |
| 2.4 | EAS/Play | 사용자 | BLOCKED | Play Console 로그인 확인 목록 작성(§7-1) |
| 2.5 | 도메인 | 사용자 | BLOCKED | 구매 이력 없음(읽기 전용 조회) |
| 2.6 | 토스페이먼츠 통합 결제(해외 포함) | 사용자 | BLOCKED | 해외 결제 심사 대기. 문의 초안 `toss-inquiry-draft.md`(미발송) |
| 2.7 | PayPal 직접 연동 | — | DEFERRED | 토스 해외 계약 범위 확인 대기. 코드 유지·Prod 비활성, PayPal 키 요청 안 함 |
| 2.8 | Google 번역 운영 | 사용자 | BLOCKED | 사용량·비용 제한 방법 정리(PRODUCTION_READINESS §0). 월 $50은 검토안 |
| 2.9 | Bilibili 상업 이용 | 사용자 | BLOCKED | 중·영 문의 초안(미발송) + P2-B 기능 플래그 |
| 2.10 | 운영 정책 문서 | 사용자/법무 | PARTIAL | `docs/policies/` 10종 t188u 반영(법률 검토 전) + 미성년자 구현 비교 `minor-policy-review.md` |
| 3.1 | 개발 지시 문서 | Grok | PASS | CODEX_HANDOFF.md(이제 Cursor 기본 / Codex 보조) |
| 4.0 | P0 기본 관리자·MOCK 차단 | Grok | PASS | PR #184, develop 36aecaa, Dev SUCCESS |
| 4.1 | P1 토스 통합 결제 검토 / PayPal 직접 | Cursor | IN PROGRESS / DEFERRED | PayPal 직접은 Prod 비활성만 |
| 4.2 | P2 Android / Bilibili 플래그 | Cursor | IN PROGRESS | |
| 4.3 | P3 빈 DB CI 고정·크레딧/정산 점검, P4 코드 항목, P5 | Cursor | IN PROGRESS / NOT TESTED | |
| 5.x | Dev 최종 검증·토스 TEST | Grok+Cursor | NOT TESTED | 토스 TEST E2E는 공식 테스트 키 필요 |
| 6.x | 출시 후보 고정 | Grok | NOT TESTED | |
| 7.x | 사용자 최종 승인 | 사용자 | NOT TESTED | |
| 8.x | 정식 전환 | 승인 후 | NOT TESTED | |

## 기존 QA 잔여 (170건 기준, 원본: Grok 박스 `검증결과/final-qa/REPORT.md`)
- NOT IMPLEMENTED 4건(중국어 간체·번체, 푸시, App Links)은 이후 PR #171~#179에서 구현·검증 보고됨 → 출시 전 회귀에서 재확인.
- PARTIAL 7건(크레딧·포인트 표시 구분, 모바일 웹 지원 등)·NOT TESTED 1건(S25 채널 수정·7개 언어)은 Phase 5에서 재검증.
