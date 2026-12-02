-- Server-side Google Play consume tracking (after credit grant). Apple uses NOT_APPLICABLE.

ALTER TABLE public.iap_store_receipts
    ADD COLUMN IF NOT EXISTS server_consume_status VARCHAR(32) NOT NULL DEFAULT 'NOT_APPLICABLE',
    ADD COLUMN IF NOT EXISTS server_consume_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS server_consume_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS server_consume_last_error TEXT;

ALTER TABLE public.iap_store_receipts
    DROP CONSTRAINT IF EXISTS iap_store_receipts_server_consume_chk;

ALTER TABLE public.iap_store_receipts
    ADD CONSTRAINT iap_store_receipts_server_consume_chk CHECK (
        server_consume_status IN ('NOT_APPLICABLE', 'PENDING', 'SUCCESS', 'FAILED'));

COMMENT ON COLUMN public.iap_store_receipts.server_consume_status IS
    'Google Play Publisher consume after credit grant. PENDING/FAILED rows are retried by scheduler or admin.';