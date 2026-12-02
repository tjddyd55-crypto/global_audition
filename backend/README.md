# Backend (Single Spring Boot)

단일 Spring Boot 애플리케이션. Flyway로 DB 스키마 관리, Hibernate ddl-auto=none (production).

## 빌드 및 실행

```bash
./mvnw -DskipTests package
java -jar target/*.jar
```

로컬에서 실행 시 Postgres URL은 `src/main/resources/application.yml` 또는 환경 변수(`SPRING_DATASOURCE_*`)로 설정.

Railway 배포: Root = `backend`, `docs/RAILWAY_RESET_RUNBOOK.md` 참고.

## Railway Development 슈퍼 관리자

Railway의 Development 백엔드 Variables에서 아래 두 값을 설정하고 재배포합니다.

- `BOOTSTRAP_SUPER_ADMIN_EMAIL` — 로그인에 사용하는 이메일
- `BOOTSTRAP_SUPER_ADMIN_PASSWORD` — 6자 이상, UTF-8 기준 최대 72바이트의 비밀번호

설정한 이메일과 일치하는 활성 계정이 있으면 그 계정을 슈퍼 관리자로 지정합니다. 일치하는 계정이 없으면 이미 Railway로 관리 중인 계정의 이메일을 바꾸거나, 처음 설정하는 경우 새 계정을 생성합니다.
그 외의 기존 슈퍼 관리자 계정은 일반 지원자 권한으로 바뀌며 계정과 데이터는 보존됩니다.
지정한 계정의 로그인 정보 또는 권한이 변경되면 기존 세션과 복구 코드가 무효화됩니다. 설정이 비어 있거나 유효하지 않으면 계정과 역할을 그대로 유지합니다.

### Production 슈퍼 관리자 (Railway 비밀 변수)

V17 시드 계정(`superadmin@audition.local`)은 V84에서 모든 환경에서 비활성화됩니다(SUSPENDED, 관리자 권한 제거, 비밀번호 무효).
Production 관리자는 Railway **Production** 백엔드 Variables에 사용자가 직접 넣습니다(값은 저장소·채팅·보고서에 남기지 않습니다).

- `BOOTSTRAP_SUPER_ADMIN_EMAIL` — 새 이메일(시드 이메일·기존 회원 이메일은 거부, 기존 회원 자동 승격 없음)
- `BOOTSTRAP_SUPER_ADMIN_PASSWORD` — 12자 이상, UTF-8 기준 최대 72바이트(공개된 시드 비밀번호는 거부)
- `BOOTSTRAP_SUPER_ADMIN_ROTATION_ID` — 선택. 비밀번호를 바꿀 때만 이전과 다른 임의 문자열로 바꿉니다(DB에는 SHA-256만 저장)

동작: 관리 계정이 없을 때만 한 번 생성합니다. 재시작·재배포해도 비밀번호와 세션은 바뀌지 않으며, 다른 관리자 권한을 회수하지 않습니다.
변수가 없고 활성 슈퍼 관리자도 없으면 기동 로그에 `ERROR [super-admin bootstrap] Production has no active super administrator`가 남습니다 → 서비스 공개 전 반드시 설정합니다.

### MOCK 결제 (fail-closed)

- `APP_PAYMENT_MOCK_ALLOWED` — 기본 `false`. `true`이고 실행 환경이 허용 목록에 있을 때만 MOCK 결제 허용
- `APP_PAYMENT_MOCK_ENVIRONMENTS` — 기본 `development,test,local`
- `APP_PAYMENT_TOSS_LIVE_ENABLED` — 기본 `false`. Prod LIVE 실행은 슈퍼관리자 결제 채널(LIVE·키·MID)과 함께 필요
- `APP_PAYMENT_PAYPAL_LIVE_ENABLED` / `APP_PAYMENT_PAYPAL_MODE` / `PAYPAL_WEBHOOK_ID` — PayPal 직접 연동(기본 비활성). Prod sandbox API 차단
- 실행 환경 이름: `RAILWAY_ENVIRONMENT_NAME` → `RAILWAY_ENVIRONMENT` → `APP_RUNTIME_ENVIRONMENT`. `production`이면 위 값과 무관하게 항상 차단
- Railway Development 백엔드에는 `APP_PAYMENT_MOCK_ALLOWED=true`, Production에는 설정하지 않습니다.

### 관리 API 403 (역할은 맞는데 API만 거절될 때)

JWT의 `role` 클레임은 **로그인 시점** DB 값으로 발급됩니다. DB에서 `users.role`을 `SUPER_ADMIN`으로 바꾼 뒤에는 **반드시 다시 로그인**해야 새 토큰에 반영됩니다.

확인/수정 예시 (PostgreSQL):

```sql
SELECT id, email, role FROM users WHERE email = 'your@email.com';
UPDATE users SET role = 'SUPER_ADMIN' WHERE email = 'your@email.com';
```

이후 프론트에서 로그아웃 → 다시 로그인 → `/admin/super` 재접속.

## 크레딧 결제(목 PG) — Flyway V18 + V19

- V18: `payment_orders` 테이블 + `credit_packages.sort_order`, `created_at` 추가.
- V19: 주문 상태 문자열 `PENDING` → `CREATED` (Java enum과 DB 정합). 상태: **CREATED → READY → PAID | FAILED | CANCELLED**.
- 유저: `POST /api/credits/prepare-payment` → `GET /api/credits/orders/{orderNo}` → (목) `POST /api/payments/callback/success|fail` (로그인 사용자·본인 주문만).
- 패키지 충전 크레딧은 `credit_transactions.type=CHARGE`, `reason=PACKAGE_PURCHASE`, `reference_id=order_no` 로만 적립; 동일 조합이 이미 있으면 재지급하지 않음.
- 실 PG 연동 시 `PaymentProvider` 구현체 추가 및 콜백을 서버 간 검증으로 바꾸면 된다.
