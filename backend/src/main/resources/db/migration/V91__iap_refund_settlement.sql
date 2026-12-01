-- IAP refund events, settlement facts, and reprocess metadata.

CREATE TABLE public.iap_refund_events (
    id UUID PRIMARY KEY,
    channel VARCHAR(16) NOT NULL,
    external_event_id VARCHAR(256) NOT NULL,
    idempotency_key VARCHAR(256) NOT NULL,
    receipt_id UUID REFERENCES public.iap_store_receipts (id),
    payment_order_id UUID REFERENCES public.payment_orders (id),
    user_id UUID,
    event_type VARCHAR(64) NOT NULL,
    credits_requested BIGINT NOT NULL DEFAULT 0,
    credits_revoked BIGINT NOT NULL DEFAULT 0,
    credits_unrecoverable BIGINT NOT NULL DEFAULT 0,
    refund_amount_minor BIGINT,
    charge_currency CHAR(3),
    store_fee_minor BIGINT,
    tax_minor BIGINT,
    settlement_phase VARCHAR(16) NOT NULL DEFAULT 'EXPECTED',
    settlement_note TEXT,
    attribution_recorded BOOLEAN NOT NULL DEFAULT FALSE,
    processed BOOLEAN NOT NULL DEFAULT TRUE,
    raw_payload JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT iap_refund_events_channel_chk CHECK (channel IN ('GOOGLE_PLAY', 'APPLE_IAP')),
    CONSTRAINT iap_refund_events_phase_chk CHECK (settlement_phase IN ('EXPECTED', 'CONFIRMED')),
    CONSTRAINT iap_refund_events_idempotency_unique UNIQUE (idempotency_key)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_iap_refund_external
    ON public.iap_refund_events (channel, external_event_id);

COMMENT ON TABLE public.iap_refund_events IS
    'Store refund/void/revoke notifications. Idempotent by idempotency_key and (channel, external_event_id).';

CREATE TABLE public.iap_settlement_facts (
    id UUID PRIMARY KEY,
    payment_order_id UUID NOT NULL REFERENCES public.payment_orders (id),
    receipt_id UUID REFERENCES public.iap_store_receipts (id),
    channel VARCHAR(16) NOT NULL,
    charge_currency CHAR(3),
    charge_amount_minor BIGINT,
    credits_issued BIGINT,
    credits_used BIGINT NOT NULL DEFAULT 0,
    free_point_credits BIGINT NOT NULL DEFAULT 0,
    store_fee_minor BIGINT,
    tax_minor BIGINT,
    refund_minor BIGINT NOT NULL DEFAULT 0,
    net_proceeds_minor BIGINT,
    applicant_country CHAR(2),
    store_country CHAR(2),
    agency_country CHAR(2),
    settlement_country CHAR(2),
    hq_share_minor BIGINT,
    country_share_minor BIGINT,
    phase VARCHAR(16) NOT NULL DEFAULT 'EXPECTED',
    fee_source VARCHAR(32),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT iap_settlement_facts_channel_chk CHECK (channel IN ('GOOGLE_PLAY', 'APPLE_IAP')),
    CONSTRAINT iap_settlement_facts_phase_chk CHECK (phase IN ('EXPECTED', 'CONFIRMED')),
    CONSTRAINT iap_settlement_facts_order_unique UNIQUE (payment_order_id)
);

COMMENT ON TABLE public.iap_settlement_facts IS
    'Per-order IAP settlement snapshot. Store fees are recorded from provider data when available; never hard-coded 15/30%.';

ALTER TABLE public.iap_store_receipts
    ADD COLUMN IF NOT EXISTS reprocess_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS last_reprocess_at TIMESTAMPTZ;

CREATE TABLE public.iap_store_events (
    id UUID PRIMARY KEY,
    channel VARCHAR(16) NOT NULL,
    event_id VARCHAR(256) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    environment VARCHAR(8),
    signature_valid BOOLEAN NOT NULL,
    duplicate BOOLEAN NOT NULL DEFAULT FALSE,
    payload_hash CHAR(64),
    status VARCHAR(32) NOT NULL,
    payment_order_id UUID REFERENCES public.payment_orders (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT iap_store_events_unique UNIQUE (channel, event_id)
);