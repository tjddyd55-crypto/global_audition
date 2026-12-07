-- 신규 회원 가입 축하 포인트(구매 불가 프로모션 포인트). 현금 전환·현금 환불 없음.
-- 회원당 1회만: 원장 dedup_key('signup-grant') 유니크 + 아래 부분 유니크 인덱스로 이중 보장.
-- 기존 회원 백필 없음.
ALTER TABLE point_entries DROP CONSTRAINT IF EXISTS point_entries_kind_check;
ALTER TABLE point_entries ADD CONSTRAINT point_entries_kind_check
    CHECK (kind IN ('EARN','AUDITION_APPLY','REFUND','ADMIN_GRANT','ADMIN_DEDUCT','REVOKE','SIGNUP_GRANT'));
CREATE UNIQUE INDEX point_entries_one_signup_grant ON point_entries(user_id) WHERE kind = 'SIGNUP_GRANT';
