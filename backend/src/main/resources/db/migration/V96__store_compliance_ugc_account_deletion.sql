-- 스토어 심사: UGC 신고·사용자 차단, 계정 탈퇴 감사 (develop V95 이후)

CREATE TABLE IF NOT EXISTS user_blocks (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blocker_user_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    blocked_user_id  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_block UNIQUE (blocker_user_id, blocked_user_id),
    CONSTRAINT chk_user_block_distinct CHECK (blocker_user_id <> blocked_user_id)
);

CREATE INDEX IF NOT EXISTS idx_user_blocks_blocker ON user_blocks (blocker_user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS content_reports (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    target_type      VARCHAR(32) NOT NULL,
    target_id        UUID NOT NULL,
    subject_user_id  UUID NOT NULL REFERENCES users (id),
    reporter_user_id UUID NOT NULL REFERENCES users (id),
    reason           VARCHAR(32) NOT NULL,
    detail           TEXT,
    status           VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    resolution_note  TEXT,
    handled_by       UUID REFERENCES users (id),
    handled_at       TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_content_report_target CHECK (
        target_type IN ('CHANNEL_VIDEO', 'CHANNEL_VIDEO_COMMENT', 'APPLICATION_COMMENT')
    ),
    CONSTRAINT chk_content_report_reason CHECK (
        reason IN ('SPAM', 'FRAUD', 'HARASSMENT', 'INAPPROPRIATE', 'HATE', 'VIOLENCE', 'OTHER')
    ),
    CONSTRAINT chk_content_report_status CHECK (
        status IN ('OPEN', 'HIDDEN', 'DELETED', 'DISMISSED')
    )
);

CREATE INDEX IF NOT EXISTS idx_content_reports_status ON content_reports (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_content_reports_target ON content_reports (target_type, target_id);

CREATE TABLE IF NOT EXISTS account_deletion_audit (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID NOT NULL,
    actor_user_id  UUID NOT NULL,
    outcome        VARCHAR(32) NOT NULL,
    detail_json    JSONB,
    requested_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at   TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_account_deletion_audit_user ON account_deletion_audit (user_id, requested_at DESC);