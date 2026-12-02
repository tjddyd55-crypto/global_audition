# Production 슈퍼 관리자 초기화 절차 (Runbook)

> 비밀번호·이메일 실제 값은 이 저장소, 채팅, 작업 보고서, PR, 스크린샷에 **절대 쓰지 않는다.** 값은 사용자가 Railway 화면에 직접 입력하거나, 승인 후 박스 `/workspace/secrets/`(권한 600)에만 보관한다.
> 구현: `backend/src/main/java/com/audition/platform/infra/SuperAdminBootstrapRunner.java`(Production 모드), Flyway V84(시드 관리자 비활성화)·V85(회전 상태). PR #184.

## 1. 동작 요약 (`RAILWAY_ENVIRONMENT_NAME=production`일 때)
| 상황 | 동작 | 로그 (`[super-admin bootstrap] …`) |
| --- | --- | --- |
| 변수 없음 + 활성 슈퍼 관리자 없음 | 아무것도 바꾸지 않고 ERROR | `Production has no active super administrator. Set …` |
| 변수 있음 + 관리 계정 없음 | 관리자 1명 생성 | `Production administrator created.` |
| 재기동(같은 회전 ID) | 변경 없음(비밀번호 변수를 바꿔도 무시) | `Production administrator already configured. No changes.` |
| 회전 ID 변경 | 비밀번호(이메일) 교체, 기존 세션 무효 | `Production administrator credentials rotated. Previous sessions are invalid.` |
| 이메일이 기존 일반 회원 것 | 거부(자동 승격 없음) | `The configured email already belongs to an existing account. …` |
| 값이 규칙 위반 | 거부 | `Production credentials rejected: … Nothing was changed.` |
- 다른 관리자 권한은 회수하지 않는다. 동시 기동은 DB advisory lock으로 한 번만 처리.
- 시드 계정 `superadmin@audition.local`은 V84로 정지·권한 제거, 공개 비밀번호로 로그인 불가(Dev에서 401 확인).

## 2. 값 규칙
- `BOOTSTRAP_SUPER_ADMIN_EMAIL`: 실제 수신 가능한 운영 담당자 이메일, 시드 이메일 금지, 기존 회원 이메일 금지.
- `BOOTSTRAP_SUPER_ADMIN_PASSWORD`: 12자 이상, 72바이트(UTF-8) 이하, 공개된 시드 비밀번호 금지. 비밀번호 관리자에서 무작위 생성(예: 20자 이상) 권장.
- `BOOTSTRAP_SUPER_ADMIN_ROTATION_ID`(선택): 교체할 때만 새 값(예: `2026-12-rot1`). 원문은 저장되지 않고 SHA-256만 DB에 기록.

## 3. 최초 설정 (정식 전환 직전, 사용자 승인 후)
1. 비밀번호 관리자에서 비밀번호 생성 → 사용자만 보관.
2. Railway → 프로젝트 → **Production** 환경 → Backend → Variables에서 `BOOTSTRAP_SUPER_ADMIN_EMAIL`, `BOOTSTRAP_SUPER_ADMIN_PASSWORD` 입력. 값은 화면에서만 입력(CLI 기록·채팅 붙여넣기 금지). 아직 배포하지 않을 때는 변수만 저장하고 배포는 승인 후.
3. 승인된 Production 배포 후 로그 확인: `Production administrator created.` 1회.
4. 웹에서 로그인 확인 → 관리자 화면 접근 확인.
5. 로그인 확인 뒤 `BOOTSTRAP_SUPER_ADMIN_EMAIL`과 `BOOTSTRAP_SUPER_ADMIN_PASSWORD`를 **둘 다 삭제 권장**(계정은 유지됨, 재기동 시 상태 점검만 함). 한쪽만 지우면 기동마다 `credentials rejected` ERROR가 남는다. 사용한 회전 ID 값은 기록해 둔다(다음 회전은 다른 값).
6. 확인: 시드 계정 로그인 401, 관리 계정 1개.

## 4. 비밀번호 교체(회전)
1. `BOOTSTRAP_SUPER_ADMIN_EMAIL`(관리 계정 이메일)과 새 비밀번호 `BOOTSTRAP_SUPER_ADMIN_PASSWORD`를 입력하고, `BOOTSTRAP_SUPER_ADMIN_ROTATION_ID`를 **이전과 다른 값**으로 입력.
2. 재기동/배포 후 로그 `credentials rotated` 확인 → 새 비밀번호 로그인, 기존 세션 로그아웃 확인.
3. 이메일·비밀번호 변수 다시 둘 다 삭제(회전 ID는 남겨도 됨).

## 5. 사고 대응
- ERROR `no active super administrator`: 2·3절대로 변수 입력 후 재기동.
- 비밀번호 분실: 4절 회전.
- 관리 계정이 정지됨(`inactive or no longer an administrator`): 자동 복구하지 않음 → DB 상태 확인 후 사용자 결정(직접 SQL 수정은 승인 후에만, 감사 기록).
- 변수 값이 유출됐다고 의심되면 즉시 4절 회전.

## 6. 금지
값을 Git·PR·이슈·채팅·보고서·스크린샷에 남기기, Dev 관리자 계정 재사용, 시드 계정 재활성화, V17 마이그레이션 수정.
