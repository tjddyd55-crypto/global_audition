# RELEASE_TASKS — 정식 출시 작업 목록

갱신: 2026-11-29 KST · 상태: PASS / PARTIAL / IN PROGRESS / WAITING FOR CODEX / BLOCKED / NOT TESTED / FAIL
Codex 상태: 사용량 제한(재설정 시각 미확인). 재개 지시는 `CODEX_HANDOFF.md`.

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
| 1.7 | 신규 설치 기본 데이터 안전성 | Codex | FAIL → WAITING FOR CODEX | V17 기본 관리자, MOCK 허용 (P0) |
| 2.1 | Railway Prod 설정 점검 | Grok | PARTIAL | Prod 자동 배포 OFF, main ruleset 적용(t185u). healthcheck·리소스 제한은 P4 |
| 2.2 | R2 버킷 | Grok/사용자 | BLOCKED | platform-assets는 다른 프로젝트 공용 → `global-audition-prod` 신규 제안(승인 필요) |
| 2.3 | Firebase Prod | 사용자 | BLOCKED | 분리 계획 작성(Spark 무료), 생성 승인 필요 |
| 2.4 | EAS/Play | 사용자 | BLOCKED | Play Console 로그인 확인 목록 작성(§7-1) |
| 2.5 | 도메인 | 사용자 | BLOCKED | 구매 이력 없음(읽기 전용 조회) |
| 2.6 | Toss | 사용자 | BLOCKED | 필요 자료 목록 작성(§7) |
| 2.7 | PayPal | Codex/사용자 | WAITING FOR CODEX | P1(첫 출시 포함) + Sandbox 자격 필요 |
| 2.8 | Google 번역 운영 | 사용자 | BLOCKED | 사용량 시뮬레이션 완료, 예산 $50/월 권장(미설정) |
| 2.9 | Bilibili 상업 이용 | 사용자 | BLOCKED | 중·영 문의 초안(미발송) + P2-B 기능 플래그 |
| 2.10 | 운영 정책 문서 | 사용자/법무 | PARTIAL | `docs/policies/` 10종 초안(법률 검토 전) |
| 3.1 | Codex 재개 지시 | Grok | PASS | CODEX_HANDOFF.md |
| 4.0 | P0 기본 관리자·MOCK 차단 | Codex | WAITING FOR CODEX | 재현·설계·테스트 14건 = CODEX_HANDOFF |
| 4.1 | P1 PayPal | Codex | WAITING FOR CODEX | 첫 출시 포함 |
| 4.2 | P2 Android / P2-B Bilibili 플래그 | Codex | WAITING FOR CODEX | |
| 4.3 | P3~P5 | Codex | WAITING FOR CODEX | |
| 5.x | Dev 최종 검증·Sandbox | Grok+Codex | NOT TESTED | |
| 6.x | 출시 후보 고정 | Grok | NOT TESTED | |
| 7.x | 사용자 최종 승인 | 사용자 | NOT TESTED | |
| 8.x | 정식 전환 | 승인 후 | NOT TESTED | |

## 기존 QA 잔여 (170건 기준, 원본: Grok 박스 `검증결과/final-qa/REPORT.md`)
- NOT IMPLEMENTED 4건(중국어 간체·번체, 푸시, App Links)은 이후 Codex PR #171~#179에서 구현·검증 보고됨 → 출시 전 회귀에서 재확인.
- PARTIAL 7건(크레딧·포인트 표시 구분, 모바일 웹 지원 등)·NOT TESTED 1건(S25 채널 수정·7개 언어)은 Phase 5에서 재검증.
