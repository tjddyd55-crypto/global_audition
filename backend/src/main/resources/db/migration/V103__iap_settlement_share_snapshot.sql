-- Persist the country contract share selected at IAP purchase so later refunds
-- cannot rewrite historical HQ/country allocation after a rate change or contract end.
-- Does not edit earlier migrations. Existing rows stay uncaptured until the next refund
-- reconstructs terms from the purchase date.

SET search_path TO public;

ALTER TABLE public.iap_settlement_facts
    ADD COLUMN IF NOT EXISTS contract_version_id UUID REFERENCES public.contract_versions (id),
    ADD COLUMN IF NOT EXISTS country_share_bps INT,
    ADD COLUMN IF NOT EXISTS share_terms_captured BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.iap_settlement_facts
    DROP CONSTRAINT IF EXISTS iap_settlement_facts_share_bps_chk;
ALTER TABLE public.iap_settlement_facts
    ADD CONSTRAINT iap_settlement_facts_share_bps_chk
    CHECK (country_share_bps IS NULL OR (country_share_bps >= 0 AND country_share_bps <= 10000));

CREATE INDEX IF NOT EXISTS idx_iap_settlement_facts_contract_version
    ON public.iap_settlement_facts (contract_version_id)
    WHERE contract_version_id IS NOT NULL;

COMMENT ON COLUMN public.iap_settlement_facts.contract_version_id IS
    'Contract version used for the purchase share snapshot. Null when no applicable rate existed.';
COMMENT ON COLUMN public.iap_settlement_facts.country_share_bps IS
    'Country revenue_share_bps copied at purchase. Refunds reuse this value.';
COMMENT ON COLUMN public.iap_settlement_facts.share_terms_captured IS
    'True after purchase (or a legacy refund backfill) stored the share terms, including a missing rate.';
