-- 가입 축하 포인트: 정규화 이메일 해시당 1회 (탈퇴 후 재가입 재지급 방지).
-- 이메일 원문은 저장하지 않는다. 기존 지급분의 해시만 기록하며 포인트를 새로 지급하지 않는다.
CREATE TABLE IF NOT EXISTS point_signup_grant_claims (
    email_hash  VARCHAR(64) PRIMARY KEY,
    user_id     UUID        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO point_signup_grant_claims (email_hash, user_id)
SELECT DISTINCT ON (h) h, user_id FROM (
    SELECT encode(sha256(convert_to(
               lower(regexp_replace(trim(u.email), '\+[^@]*@', '@')), 'UTF8')), 'hex') AS h,
           e.user_id
    FROM point_entries e
    JOIN users u ON u.id = e.user_id
    WHERE e.kind = 'SIGNUP_GRANT' AND u.email NOT LIKE '%@deleted.invalid'
) s
ON CONFLICT (email_hash) DO NOTHING;
