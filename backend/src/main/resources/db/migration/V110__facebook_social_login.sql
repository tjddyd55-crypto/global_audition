-- Facebook 소셜 신원과 Meta 데이터 삭제 콜백 기록. 기존 V106 CHECK 는 새 마이그레이션에서만 확장한다.
ALTER TABLE user_social_accounts
    DROP CONSTRAINT IF EXISTS user_social_accounts_provider_check;

ALTER TABLE user_social_accounts
    ADD CONSTRAINT user_social_accounts_provider_check
    CHECK (provider IN ('GOOGLE', 'APPLE', 'FACEBOOK'));

CREATE TABLE facebook_data_deletion_requests (
    id UUID PRIMARY KEY,
    confirmation_code TEXT NOT NULL UNIQUE,
    facebook_user_id TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX facebook_data_deletion_requests_created
    ON facebook_data_deletion_requests(created_at);
