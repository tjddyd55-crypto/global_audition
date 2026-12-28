-- 캐스팅 제안 1:1 스레드와 오디션·면접 일정.
-- 계약·결제·크레딧과 연결하지 않는다. 기존 제안 상태 전이는 그대로 둔다.

CREATE TABLE casting_thread_messages (
    id UUID PRIMARY KEY,
    offer_id UUID NOT NULL REFERENCES casting_offers(id) ON DELETE CASCADE,
    sender_user_id UUID NOT NULL REFERENCES users(id),
    sender_role TEXT NOT NULL,
    body TEXT NOT NULL,
    material_url TEXT,
    material_label TEXT,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_casting_message_role CHECK (sender_role IN ('AGENCY', 'APPLICANT')),
    CONSTRAINT chk_casting_message_body CHECK (char_length(body) BETWEEN 1 AND 2000),
    CONSTRAINT chk_casting_message_label CHECK (material_label IS NULL OR char_length(material_label) BETWEEN 1 AND 80),
    CONSTRAINT chk_casting_message_url CHECK (
        material_url IS NULL OR material_url ~* '^https://[^[:space:]]+$'
    )
);
CREATE INDEX idx_casting_thread_messages_offer ON casting_thread_messages(offer_id, created_at);
CREATE INDEX idx_casting_thread_messages_unread
    ON casting_thread_messages(offer_id)
    WHERE read_at IS NULL;

CREATE TABLE casting_interview_schedules (
    id UUID PRIMARY KEY,
    offer_id UUID NOT NULL REFERENCES casting_offers(id) ON DELETE CASCADE,
    proposed_by_user_id UUID NOT NULL REFERENCES users(id),
    mode TEXT NOT NULL,
    display_timezone TEXT NOT NULL,
    meeting_url TEXT,
    venue_address TEXT,
    notes TEXT,
    status TEXT NOT NULL,
    confirmed_slot_id UUID,
    confirmed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_interview_mode CHECK (mode IN ('ONLINE', 'OFFLINE')),
    CONSTRAINT chk_interview_status CHECK (
        status IN ('PROPOSED', 'CONFIRMED', 'RESCHEDULE_REQUESTED', 'CANCELLED')
    ),
    CONSTRAINT chk_interview_timezone CHECK (char_length(display_timezone) BETWEEN 1 AND 64),
    CONSTRAINT chk_interview_place CHECK (
        (mode = 'ONLINE' AND meeting_url IS NOT NULL AND venue_address IS NULL)
        OR (mode = 'OFFLINE' AND venue_address IS NOT NULL AND meeting_url IS NULL)
    ),
    CONSTRAINT chk_interview_meeting_url CHECK (
        meeting_url IS NULL OR meeting_url ~* '^https://[^[:space:]]+$'
    ),
    CONSTRAINT chk_interview_venue CHECK (
        venue_address IS NULL OR char_length(venue_address) BETWEEN 1 AND 200
    ),
    CONSTRAINT chk_interview_notes CHECK (notes IS NULL OR char_length(notes) BETWEEN 1 AND 1000),
    CONSTRAINT chk_interview_confirmed CHECK (
        (status = 'CONFIRMED' AND confirmed_slot_id IS NOT NULL AND confirmed_at IS NOT NULL)
        OR (status <> 'CONFIRMED')
    ),
    CONSTRAINT chk_interview_version CHECK (version >= 0)
);

CREATE UNIQUE INDEX uq_casting_interview_open
    ON casting_interview_schedules(offer_id)
    WHERE status IN ('PROPOSED', 'CONFIRMED', 'RESCHEDULE_REQUESTED');
CREATE INDEX idx_casting_interview_offer ON casting_interview_schedules(offer_id, created_at DESC);

CREATE TABLE casting_interview_slots (
    id UUID PRIMARY KEY,
    schedule_id UUID NOT NULL REFERENCES casting_interview_schedules(id) ON DELETE CASCADE,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_interview_slot_bounds CHECK (ends_at > starts_at)
);
CREATE INDEX idx_casting_interview_slots_schedule ON casting_interview_slots(schedule_id, starts_at);

ALTER TABLE casting_interview_schedules
    ADD CONSTRAINT fk_interview_confirmed_slot
    FOREIGN KEY (confirmed_slot_id) REFERENCES casting_interview_slots(id);
