-- Google / Apple 소셜 신원 연결. 비밀번호 없는 소셜 전용 계정은 password_login_enabled=false.
ALTER TABLE users
    ADD COLUMN password_login_enabled BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE user_social_accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider TEXT NOT NULL CHECK (provider IN ('GOOGLE', 'APPLE')),
    provider_subject TEXT NOT NULL,
    email TEXT,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    private_relay BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (provider, provider_subject)
);
CREATE INDEX user_social_accounts_user ON user_social_accounts(user_id);
CREATE INDEX user_social_accounts_email ON user_social_accounts(email) WHERE email IS NOT NULL;
