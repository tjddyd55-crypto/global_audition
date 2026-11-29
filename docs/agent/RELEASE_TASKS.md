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
| 1.3 | Prod 볼륨 `ed4be631` 삭제 | 사용자 | BLOCKED | Dev와 ID 공유, 대시보드 확인 필요 |
| 1.4 | 영구 저장·사설망·공개 TCP 제거 | Grok | PASS | |
| 1.5 | Dev 보존 확인 | Grok | PASS | 전후 동일 |
| 1.6 | Flyway V1→V83 신규 설치 리허설 | Grok | PASS | 83건, validate, 멱등 |
| 1.7 | 신규 설치 기본 데이터 안전성 | Codex | FAIL → WAITING FOR CODEX | V17 기본 관리자, MOCK 허용 (P0) |
| 2.1 | Railway Prod 설정 점검 | Grok | PARTIAL | 과거 실패 로그 없음 |
| 2.2 | R2 버킷 | Grok/사용자 | PARTIAL | platform-assets 확정 필요 |
| 2.3 | Firebase Prod | 사용자 | BLOCKED | Prod 프로젝트 없음 |
| 2.4 | EAS/Play | 사용자 | BLOCKED | Play 앱 서명·versionCode 확인 필요 |
| 2.5 | 도메인 | 사용자 | BLOCKED | 운영 도메인 없음 |
| 2.6 | Toss | 사용자 | BLOCKED | 가맹점 증빙 없음 |
| 2.7 | PayPal | Codex/사용자 | WAITING FOR CODEX | 코드 FAIL + 자격 증명 필요 |
| 2.8 | Google 번역 운영 | 사용자 | BLOCKED | GCP 로그인 필요 |
| 2.9 | Bilibili 상업 이용 | 사용자 | BLOCKED | 비상업 조항, 문의 여부 결정 |
| 2.10 | 운영 정책 문서 | 사용자/법무 | BLOCKED | 약관·개인정보 페이지 없음 |
| 3.1 | Codex 재개 지시 | Grok | PASS | CODEX_HANDOFF.md |
| 4.x | P0~P5 개발 | Codex | WAITING FOR CODEX | |
| 5.x | Dev 최종 검증·Sandbox | Grok+Codex | NOT TESTED | |
| 6.x | 출시 후보 고정 | Grok | NOT TESTED | |
| 7.x | 사용자 최종 승인 | 사용자 | NOT TESTED | |
| 8.x | 정식 전환 | 승인 후 | NOT TESTED | |

## 기존 QA 잔여 (170건 기준, 원본: Grok 박스 `검증결과/final-qa/REPORT.md`)
- NOT IMPLEMENTED 4건(중국어 간체·번체, 푸시, App Links)은 이후 Codex PR #171~#179에서 구현·검증 보고됨 → 출시 전 회귀에서 재확인.
- PARTIAL 7건(크레딧·포인트 표시 구분, 모바일 웹 지원 등)·NOT TESTED 1건(S25 채널 수정·7개 언어)은 Phase 5에서 재검증.
