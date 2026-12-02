# Cursor 기본 모델 자동화 연결 검증

이 문서는 기능 변경 없이, GitHub Issue → cursor-gate → Cursor 기본 모델 → develop PR 연결이 한 번 성립했는지만 기록한다.

## 웹훅 컨텍스트 확인

| 항목 | 확인 값 | 결과 |
| --- | --- | --- |
| Issue 번호 | 213 | 웹훅 context 와 일치 |
| 기준 브랜치 (`base_branch`) | develop | 웹훅 context 와 일치 |
| 게이트 통과 | `<!-- cursor-gate:start issue=213 run=46784013930 -->` | 같은 run 의 통과 댓글 있음 |
| 진행 라벨 | `cursor-in-progress` | 있음 |
| 기존 완료 보고 | `<!-- cursor-report issue=213 -->` | 없음 (중복 실행 아님) |
| 같은 Issue 의 열린 PR | 없음 | 중복 실행 아님 |

## 이번 변경

- 추가 파일: `.github/cursor/connection-smoke-test.md` 한 개
- 기능 개발, 앱·테스트·DB·결제·권한·배포·인프라 변경: 없음
- PR 대상 브랜치: `develop`
- 병합·배포: 하지 않음

비밀값, 개인정보, 운영 데이터는 이 문서에 적지 않는다.
