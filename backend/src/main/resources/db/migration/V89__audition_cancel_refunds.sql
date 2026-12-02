-- 기획사 오디션 취소 · 지원비 반환 (정책 확정)
ALTER TABLE public.auditions DROP CONSTRAINT IF EXISTS auditions_status_check;
ALTER TABLE public.auditions ADD CONSTRAINT auditions_status_check
    CHECK (status IN ('DRAFT', 'OPEN', 'CLOSED', 'CANCELLED'));

ALTER TABLE public.auditions
    ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS cancelled_by_user_id UUID REFERENCES public.users (id),
    ADD COLUMN IF NOT EXISTS cancel_reason TEXT;

COMMENT ON COLUMN public.auditions.cancel_reason IS '기획사 오디션 취소 사유(관리자 입력).';

CREATE TABLE IF NOT EXISTS public.application_refunds (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL UNIQUE REFERENCES public.applications (id) ON DELETE CASCADE,
    audition_id UUID NOT NULL REFERENCES public.auditions (id) ON DELETE CASCADE,
    initiated_by_user_id UUID NOT NULL REFERENCES public.users (id),
    status TEXT NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED')),
    payment_rail TEXT NOT NULL CHECK (payment_rail IN ('NONE', 'CREDIT', 'POINT')),
    credit_refund_transaction_id UUID REFERENCES public.credit_transactions (id),
    point_refund_entry_id UUID REFERENCES public.point_entries (id),
    credit_paid_restored BIGINT NOT NULL DEFAULT 0,
    credit_free_restored BIGINT NOT NULL DEFAULT 0,
    point_amount_restored BIGINT NOT NULL DEFAULT 0,
  failure_reason TEXT,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_application_refunds_audition ON public.application_refunds (audition_id);

CREATE TABLE IF NOT EXISTS public.application_credit_refund_restores (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES public.applications (id) ON DELETE CASCADE,
    usage_credit_transaction_id UUID NOT NULL REFERENCES public.credit_transactions (id),
    bucket TEXT NOT NULL CHECK (bucket IN ('PAID', 'FREE')),
    credits BIGINT NOT NULL CHECK (credits > 0),
    payment_order_id UUID REFERENCES public.payment_orders (id),
    cash_usd BIGINT,
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_application_refund_restore_bucket UNIQUE (application_id, bucket)
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_credit_tx_app_cancel_refund
    ON public.credit_transactions (user_id, reference_id)
    WHERE type = 'CHARGE' AND reason = 'AUDITION_CANCEL_REFUND';

CREATE TABLE IF NOT EXISTS public.audition_cancel_settlement_adjustments (
    id UUID PRIMARY KEY,
    application_refund_id UUID NOT NULL REFERENCES public.application_refunds (id),
    settlement_id UUID NOT NULL REFERENCES public.monthly_settlements (id),
    delta_base_usd BIGINT NOT NULL,
    reason TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);