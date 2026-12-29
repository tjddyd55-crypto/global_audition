-- iOS APNs 설치·전송 큐. Android Expo 푸시 테이블(V82)과 분리해 기존 Android 경로를 유지한다.
CREATE TABLE ios_push_installations (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE NOT NULL,
    apns_token TEXT NOT NULL UNIQUE,
    locale VARCHAR(16) NOT NULL,
    registered_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    refreshed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE INDEX ios_push_installations_user ON ios_push_installations(user_id) WHERE active;

CREATE TABLE ios_push_deliveries (
    installation_id UUID NOT NULL REFERENCES ios_push_installations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    notification_id UUID NOT NULL,
    kind TEXT NOT NULL,
    link TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','DELIVERED','FAILED')),
    next_attempt TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    attempts INT NOT NULL DEFAULT 0,
    apns_id TEXT,
    error_code TEXT,
    PRIMARY KEY (installation_id, notification_id)
);
CREATE INDEX ios_push_delivery_queue ON ios_push_deliveries(next_attempt)
    WHERE status = 'PENDING';
