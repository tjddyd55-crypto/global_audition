-- 지원·채널 영상 링크의 검증 상태와 공개 메타데이터를 저장한다.
-- 기존 행은 UNVERIFIED 로 두고, 제출·재검사 때 서버가 갱신한다.

ALTER TABLE application_videos
    ADD COLUMN IF NOT EXISTS provider TEXT,
    ADD COLUMN IF NOT EXISTS normalized_url TEXT,
    ADD COLUMN IF NOT EXISTS validation_status TEXT NOT NULL DEFAULT 'UNVERIFIED',
    ADD COLUMN IF NOT EXISTS validation_reason TEXT,
    ADD COLUMN IF NOT EXISTS duration_seconds INTEGER,
    ADD COLUMN IF NOT EXISTS last_checked_at TIMESTAMPTZ;

ALTER TABLE application_videos
    DROP CONSTRAINT IF EXISTS application_videos_validation_status_chk;
ALTER TABLE application_videos
    ADD CONSTRAINT application_videos_validation_status_chk
    CHECK (validation_status IN ('VERIFIED', 'UNAVAILABLE', 'UNVERIFIED', 'UNSUPPORTED'));

ALTER TABLE application_videos
    DROP CONSTRAINT IF EXISTS application_videos_duration_chk;
ALTER TABLE application_videos
    ADD CONSTRAINT application_videos_duration_chk
    CHECK (duration_seconds IS NULL OR duration_seconds >= 0);

ALTER TABLE channel_videos
    ADD COLUMN IF NOT EXISTS provider TEXT,
    ADD COLUMN IF NOT EXISTS normalized_url TEXT,
    ADD COLUMN IF NOT EXISTS validation_status TEXT NOT NULL DEFAULT 'UNVERIFIED',
    ADD COLUMN IF NOT EXISTS validation_reason TEXT,
    ADD COLUMN IF NOT EXISTS duration_seconds INTEGER,
    ADD COLUMN IF NOT EXISTS last_checked_at TIMESTAMPTZ;

ALTER TABLE channel_videos
    DROP CONSTRAINT IF EXISTS channel_videos_validation_status_chk;
ALTER TABLE channel_videos
    ADD CONSTRAINT channel_videos_validation_status_chk
    CHECK (validation_status IN ('VERIFIED', 'UNAVAILABLE', 'UNVERIFIED', 'UNSUPPORTED'));

ALTER TABLE channel_videos
    DROP CONSTRAINT IF EXISTS channel_videos_duration_chk;
ALTER TABLE channel_videos
    ADD CONSTRAINT channel_videos_duration_chk
    CHECK (duration_seconds IS NULL OR duration_seconds >= 0);

CREATE INDEX IF NOT EXISTS application_videos_validation_status_idx
    ON application_videos (validation_status, last_checked_at);
CREATE INDEX IF NOT EXISTS channel_videos_validation_status_idx
    ON channel_videos (validation_status, last_checked_at);
