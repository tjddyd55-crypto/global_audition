-- 추천 코드·귀속·보상 정책·감사 기록.
-- 기존 point_invite_codes / point_referrals 와 병행하며, 신규 보상은 이 정책이 켜져 있을 때만 지급한다.

CREATE TABLE referral_reward_policy (
    singleton BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (singleton),
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ledger TEXT NOT NULL DEFAULT 'POINTS' CHECK (ledger IN ('POINTS', 'CREDITS')),
    reward_amount BIGINT NOT NULL DEFAULT 100 CHECK (reward_amount BETWEEN 1 AND 1000000),
    per_user_cap INTEGER NOT NULL DEFAULT 10 CHECK (per_user_cap BETWEEN 1 AND 1000),
    milestone TEXT NOT NULL DEFAULT 'QUALIFIED_SIGNUP'
        CHECK (milestone IN ('QUALIFIED_SIGNUP', 'FIRST_APPLICATION')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_by UUID
);
INSERT INTO referral_reward_policy(singleton) VALUES (TRUE);

CREATE TABLE referral_codes (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    code TEXT NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (char_length(code) BETWEEN 8 AND 36)
);

CREATE TABLE referral_attributions (
    invited_user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    inviter_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code TEXT NOT NULL,
    captured_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    qualified_at TIMESTAMPTZ,
    rewarded_at TIMESTAMPTZ,
    CHECK (invited_user_id <> inviter_user_id)
);
CREATE INDEX referral_attributions_inviter_idx ON referral_attributions (inviter_user_id, rewarded_at);

CREATE TABLE referral_reward_audit (
    id UUID PRIMARY KEY,
    inviter_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    invited_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    ledger TEXT NOT NULL CHECK (ledger IN ('POINTS', 'CREDITS')),
    amount BIGINT NOT NULL CHECK (amount > 0),
    milestone TEXT NOT NULL,
    ledger_reference TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (invited_user_id)
);

-- 기존 UUID 초대 코드를 신규 테이블로 옮긴다.
INSERT INTO referral_codes(user_id, code)
SELECT user_id, code::text FROM point_invite_codes
ON CONFLICT DO NOTHING;

INSERT INTO referral_attributions(invited_user_id, inviter_user_id, code, captured_at, qualified_at, rewarded_at)
SELECT r.invited_user_id, r.inviter_user_id, COALESCE(c.code::text, r.inviter_user_id::text),
       r.created_at, r.completed_at, r.completed_at
FROM point_referrals r
LEFT JOIN point_invite_codes c ON c.user_id = r.inviter_user_id
ON CONFLICT DO NOTHING;
