# 회원 탈퇴 정책 (구현 기준)

## 대상

- **지원자(APPLICANT)**: 설정 화면에서 비밀번호 재확인 후 탈퇴 (`POST /api/me/account-deletion`).
- **기획사·국가·본사 관리자**: 자가 탈퇴 차단. 고객지원 경유.
- **슈퍼관리자**: 자가 탈퇴 금지.

## 차단 조건 (eligibility `blockers`)

- 진행 중 결제 (`payment_orders` CREATED/READY)
- 진행 중 고객 결제 링크 (ISSUED/IN_PROGRESS)
- 미응답 캐스팅 제안 (SENT/READ)

## 처리

1. 잔여 크레딧: 동의 시 `ACCOUNT_DELETION_FORFEIT` 원장 기록, 지갑 0, lot 잔량 0.
2. 본인 공개 콘텐츠: 채널·영상 비공개, moderation hidden.
3. 본인 지원서: `applications`의 applicant_name·intro·message 가명화 (타인 오디션 데이터 미삭제).
4. 계정: `account_status=DELETED`, 이메일·닉네임 가명, 토큰 무효화(`bootstrap_credential_version` 갱신).
5. 감사: `account_deletion_audit` 기록.

## Google Play

- 공개 안내: `/[locale]/account-deletion`
- 앱: 프로필 → 회원 탈퇴