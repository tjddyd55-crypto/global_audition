-- Native store in-app purchase (consumable credits). Existing Toss/PayPal paths unchanged.

CREATE TABLE public.iap_store_products (
    id UUID PRIMARY KEY,
    credit_package_id UUID NOT NULL REFERENCES public.credit_packages (id),
    google_product_id VARCHAR(120),
    apple_product_id VARCHAR(120),
    google_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    apple_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT iap_store_products_package_unique UNIQUE (credit_package_id),
    CONSTRAINT iap_store_products_google_chk CHECK (
        google_product_id IS NULL OR length(trim(google_product_id)) > 0),
    CONSTRAINT iap_store_products_apple_chk CHECK (
        apple_product_id IS NULL OR length(trim(apple_product_id)) > 0)
);

COMMENT ON TABLE public.iap_store_products IS
    'Maps internal credit_packages to Google Play / Apple App Store product IDs. Store prices are authoritative on device.';

CREATE TABLE public.iap_store_receipts (
    id UUID PRIMARY KEY,
    channel VARCHAR(16) NOT NULL,
    store_transaction_id VARCHAR(256) NOT NULL,
    purchase_token VARCHAR(512),
    payment_order_id UUID REFERENCES public.payment_orders (id),
    user_id UUID NOT NULL,
    credit_package_id UUID NOT NULL,
    store_product_id VARCHAR(120) NOT NULL,
    environment VARCHAR(8) NOT NULL,
    verification_status VARCHAR(32) NOT NULL,
    consume_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    verified_at TIMESTAMPTZ,
    consume_ack_at TIMESTAMPTZ,
    fail_reason TEXT,
    raw_payload JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT iap_store_receipts_channel_chk CHECK (channel IN ('GOOGLE_PLAY', 'APPLE_IAP')),
    CONSTRAINT iap_store_receipts_env_chk CHECK (environment IN ('TEST', 'LIVE')),
    CONSTRAINT iap_store_receipts_verification_chk CHECK (verification_status IN (
        'PENDING', 'VERIFIED', 'FAILED', 'REJECTED')),
    CONSTRAINT iap_store_receipts_consume_chk CHECK (consume_status IN (
        'PENDING', 'ACKED', 'NOT_REQUIRED', 'FAILED')),
    CONSTRAINT iap_store_receipts_tx_unique UNIQUE (channel, store_transaction_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_iap_store_receipts_purchase_token
    ON public.iap_store_receipts (purchase_token)
    WHERE purchase_token IS NOT NULL;

COMMENT ON TABLE public.iap_store_receipts IS
    'One row per verified store transaction. Idempotency anchor for duplicate purchase tokens / transaction IDs.';

INSERT INTO public.payment_provider_configs (
    id, adapter_code, display_name, environment, countries, currencies, methods,
    contract_status, enabled, implemented, connection_status
) VALUES
    ('GOOGLE_PLAY', 'GOOGLE_PLAY', 'Google Play Billing', 'TEST', '', 'USD', 'IN_APP',
     'NOT_CONFIGURED', FALSE, TRUE, 'NOT_CHECKED'),
    ('APPLE_IAP', 'APPLE_IAP', 'Apple In-App Purchase', 'TEST', '', 'USD', 'IN_APP',
     'NOT_CONFIGURED', FALSE, TRUE, 'NOT_CHECKED');