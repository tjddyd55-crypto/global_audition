-- 고객지원 개인 결제 링크 (Flyway V95 — develop V93 IAP, 예상 V94 PayPal #224 이후)
-- 병합 직전: origin/develop 에서 max(Vnn) 재확인 후 번호 충돌 시 V96+ 로만 리네임 (기존 파일 수정 금지)

ALTER TABLE platform_payment_settings
    ADD COLUMN IF NOT EXISTS customer_payment_link_enabled BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS customer_payment_link_issuer_grants (
    user_id    UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    granted_by UUID NOT NULL REFERENCES users (id),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS customer_payment_links (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    token_hash               CHAR(64) NOT NULL,
    target_user_id           UUID NOT NULL REFERENCES users (id),
    issued_by_admin_id       UUID NOT NULL REFERENCES users (id),
    package_id               UUID REFERENCES credit_packages (id),
    allow_user_package_choice BOOLEAN NOT NULL DEFAULT FALSE,
    issue_reason             TEXT NOT NULL,
    support_ticket_ref       VARCHAR(128),
    link_status              VARCHAR(24) NOT NULL,
    expires_at               TIMESTAMPTZ NOT NULL,
    max_successful_payments  INT NOT NULL DEFAULT 1,
    successful_payment_count INT NOT NULL DEFAULT 0,
    active_order_no          VARCHAR(64),
    security_code_hash       CHAR(64) NOT NULL,
    revoked_at               TIMESTAMPTZ,
    revoked_by               UUID REFERENCES users (id),
    superseded_by_id         UUID REFERENCES customer_payment_links (id),
    created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT customer_payment_links_token_hash_uq UNIQUE (token_hash),
    CONSTRAINT customer_payment_links_status_chk CHECK (
        link_status IN ('ISSUED', 'IN_PROGRESS', 'USED', 'EXPIRED', 'REVOKED')
    ),
    CONSTRAINT customer_payment_links_max_pay_chk CHECK (
        max_successful_payments >= 1 AND max_successful_payments <= 10
    ),
    CONSTRAINT customer_payment_links_success_cnt_chk CHECK (
        successful_payment_count >= 0 AND successful_payment_count <= max_successful_payments
    )
);

CREATE INDEX IF NOT EXISTS customer_payment_links_target_user_idx
    ON customer_payment_links (target_user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS customer_payment_links_issued_by_idx
    ON customer_payment_links (issued_by_admin_id, created_at DESC);

CREATE INDEX IF NOT EXISTS customer_payment_links_status_expires_idx
    ON customer_payment_links (link_status, expires_at);

ALTER TABLE payment_orders
    ADD COLUMN IF NOT EXISTS customer_payment_link_id UUID REFERENCES customer_payment_links (id);

CREATE INDEX IF NOT EXISTS payment_orders_customer_payment_link_idx
    ON payment_orders (customer_payment_link_id)
    WHERE customer_payment_link_id IS NOT NULL;