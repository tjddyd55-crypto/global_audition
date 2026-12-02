-- Orphan refund events (UNKNOWN_RECEIPT) keyed by store token/transaction for later verify blocking.

ALTER TABLE public.iap_refund_events
    ADD COLUMN IF NOT EXISTS store_purchase_token VARCHAR(512),
    ADD COLUMN IF NOT EXISTS store_transaction_id VARCHAR(256),
    ADD COLUMN IF NOT EXISTS original_transaction_id VARCHAR(256);

CREATE INDEX IF NOT EXISTS idx_iap_refund_store_token
    ON public.iap_refund_events (channel, store_purchase_token)
    WHERE store_purchase_token IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_iap_refund_store_tx
    ON public.iap_refund_events (channel, store_transaction_id)
    WHERE store_transaction_id IS NOT NULL;