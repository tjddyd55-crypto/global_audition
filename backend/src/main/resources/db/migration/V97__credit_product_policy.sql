-- Credit product policy on the existing package, order, IAP, and payment-link tables.
-- V96 is reserved for the open store-compliance migration. This file does not edit older migrations.
-- Does not enable LIVE payments, does not delete balances or payment history, and does not
-- treat the illustrative 15%/30% store prices as confirmed store prices or settlement fees.

SET search_path TO public;

ALTER TABLE public.credit_packages
    ADD COLUMN IF NOT EXISTS product_code VARCHAR(32),
    ADD COLUMN IF NOT EXISTS description TEXT,
    ADD COLUMN IF NOT EXISTS featured BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS sale_starts_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS sale_ends_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS toss_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS paypal_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS personal_link_enabled BOOLEAN NOT NULL DEFAULT TRUE;

CREATE UNIQUE INDEX IF NOT EXISTS uq_credit_packages_product_code
    ON public.credit_packages (product_code)
    WHERE product_code IS NOT NULL;

ALTER TABLE public.credit_packages
    DROP CONSTRAINT IF EXISTS credit_packages_product_code_chk;
ALTER TABLE public.credit_packages
    ADD CONSTRAINT credit_packages_product_code_chk
    CHECK (product_code IS NULL OR product_code ~ '^credits_[0-9]{3,}$');

ALTER TABLE public.platform_payment_settings
    ADD COLUMN IF NOT EXISTS min_credit_purchase INT NOT NULL DEFAULT 5,
    ADD COLUMN IF NOT EXISTS customer_payment_link_ttl_hours INT NOT NULL DEFAULT 72;

ALTER TABLE public.platform_payment_settings
    DROP CONSTRAINT IF EXISTS platform_payment_settings_min_credit_chk;
ALTER TABLE public.platform_payment_settings
    ADD CONSTRAINT platform_payment_settings_min_credit_chk
    CHECK (min_credit_purchase >= 1 AND min_credit_purchase <= 100000);

ALTER TABLE public.platform_payment_settings
    DROP CONSTRAINT IF EXISTS platform_payment_settings_link_ttl_chk;
ALTER TABLE public.platform_payment_settings
    ADD CONSTRAINT platform_payment_settings_link_ttl_chk
    CHECK (customer_payment_link_ttl_hours >= 1 AND customer_payment_link_ttl_hours <= 720);

ALTER TABLE public.payment_orders
    ADD COLUMN IF NOT EXISTS product_code VARCHAR(32),
    ADD COLUMN IF NOT EXISTS package_name_snapshot TEXT,
    ADD COLUMN IF NOT EXISTS sale_channel VARCHAR(32);

COMMENT ON COLUMN public.payment_orders.product_code IS
    'Product code copied at order creation. Later catalog edits do not change this row.';
COMMENT ON COLUMN public.payment_orders.package_name_snapshot IS
    'Package name copied at order creation.';
COMMENT ON COLUMN public.payment_orders.sale_channel IS
    'WEB_TOSS, WEB_PAYPAL, WEB_MOCK, PERSONAL_LINK, GOOGLE_PLAY, or APPLE_IAP at order creation.';

CREATE INDEX IF NOT EXISTS idx_payment_orders_package
    ON public.payment_orders (package_id);

ALTER TABLE public.iap_store_products
    ADD COLUMN IF NOT EXISTS android_target_price_usd NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS ios_target_price_usd NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS android_recorded_price_amount NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS android_recorded_price_currency CHAR(3),
    ADD COLUMN IF NOT EXISTS ios_recorded_price_amount NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS ios_recorded_price_currency CHAR(3),
    ADD COLUMN IF NOT EXISTS google_registration_status VARCHAR(24) NOT NULL DEFAULT 'UNREGISTERED',
    ADD COLUMN IF NOT EXISTS apple_registration_status VARCHAR(24) NOT NULL DEFAULT 'UNREGISTERED',
    ADD COLUMN IF NOT EXISTS price_example_15_usd NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS price_example_30_usd NUMERIC(12, 2),
    ADD COLUMN IF NOT EXISTS target_price_basis VARCHAR(32) NOT NULL DEFAULT 'UNCONFIRMED';

ALTER TABLE public.iap_store_products
    DROP CONSTRAINT IF EXISTS iap_store_products_google_reg_chk;
ALTER TABLE public.iap_store_products
    ADD CONSTRAINT iap_store_products_google_reg_chk
    CHECK (google_registration_status IN ('UNREGISTERED', 'MAPPED', 'REGISTERED'));

ALTER TABLE public.iap_store_products
    DROP CONSTRAINT IF EXISTS iap_store_products_apple_reg_chk;
ALTER TABLE public.iap_store_products
    ADD CONSTRAINT iap_store_products_apple_reg_chk
    CHECK (apple_registration_status IN ('UNREGISTERED', 'MAPPED', 'REGISTERED'));

ALTER TABLE public.iap_store_products
    DROP CONSTRAINT IF EXISTS iap_store_products_target_basis_chk;
ALTER TABLE public.iap_store_products
    ADD CONSTRAINT iap_store_products_target_basis_chk
    CHECK (target_price_basis IN ('UNCONFIRMED', 'ADMIN_SET'));

COMMENT ON COLUMN public.iap_store_products.android_target_price_usd IS
    'Planning target only. Editing it does not change the Google Play price.';
COMMENT ON COLUMN public.iap_store_products.android_recorded_price_amount IS
    'Admin-recorded store price. Not synced from Google Play.';
COMMENT ON COLUMN public.iap_store_products.price_example_15_usd IS
    'Illustrative tier if a 15% program were confirmed. Not a store price and not a settlement fee.';

CREATE TABLE IF NOT EXISTS public.credit_package_countries (
    package_id UUID NOT NULL REFERENCES public.credit_packages (id) ON DELETE CASCADE,
    country_code CHAR(2) NOT NULL,
    PRIMARY KEY (package_id, country_code)
);

COMMENT ON TABLE public.credit_package_countries IS
    'Optional allow-list. No rows means the package is not country-restricted.';

CREATE TABLE IF NOT EXISTS public.platform_store_fee_policies (
    platform VARCHAR(16) PRIMARY KEY,
    fee_rate_bps INT,
    program_status VARCHAR(32) NOT NULL DEFAULT 'UNCONFIRMED',
    notes TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_by UUID,
    CONSTRAINT platform_store_fee_policies_platform_chk CHECK (platform IN ('ANDROID', 'IOS')),
    CONSTRAINT platform_store_fee_policies_status_chk CHECK (program_status IN ('UNCONFIRMED', 'CONFIRMED')),
    CONSTRAINT platform_store_fee_policies_bps_chk CHECK (fee_rate_bps IS NULL OR (fee_rate_bps >= 0 AND fee_rate_bps <= 10000))
);

COMMENT ON TABLE public.platform_store_fee_policies IS
    'Admin planning rate per store. Never copied into settlement facts as the actual fee.';

INSERT INTO public.platform_store_fee_policies (platform, fee_rate_bps, program_status, notes)
VALUES
    ('ANDROID', NULL, 'UNCONFIRMED', '15% program is not confirmed. Do not activate store products from this row.'),
    ('IOS', NULL, 'UNCONFIRMED', '15% program is not confirmed. Do not activate store products from this row.')
ON CONFLICT (platform) DO NOTHING;

CREATE OR REPLACE FUNCTION public.reconcile_credit_catalog()
RETURNS jsonb
LANGUAGE plpgsql
AS $reconcile$
DECLARE
    spec record;
    chosen uuid;
    candidate uuid;
    inserted_count int := 0;
    reconciled_count int := 0;
    deactivated_count int := 0;
    touched int;
BEGIN
    UPDATE public.credit_packages
       SET active = FALSE,
           updated_at = NOW()
     WHERE credits IN (1, 3)
       AND product_code IS NULL
       AND active = TRUE;
    GET DIAGNOSTICS deactivated_count = ROW_COUNT;

    FOR spec IN
        SELECT *
        FROM (VALUES
            ('credits_005'::text, 5::int, '5 Credits'::text, 10::int, 5.99::numeric, 7.49::numeric),
            ('credits_010', 10, '10 Credits', 20, 11.99, 14.99),
            ('credits_030', 30, '30 Credits', 30, 35.99, 42.99),
            ('credits_050', 50, '50 Credits', 40, 59.99, 71.99),
            ('credits_100', 100, '100 Credits', 50, 117.99, 142.99),
            ('credits_150', 150, '150 Credits', 60, 176.99, 214.99)
        ) AS v(code, credits, canonical_name, sort_order, example15, example30)
    LOOP
        SELECT id INTO chosen
        FROM public.credit_packages
        WHERE product_code = spec.code
        LIMIT 1;

        IF chosen IS NULL THEN
            SELECT p.id INTO candidate
            FROM public.credit_packages p
            LEFT JOIN public.iap_store_products m ON m.credit_package_id = p.id
            WHERE p.product_code IS NULL
              AND p.credits = spec.credits
            ORDER BY
                CASE WHEN lower(btrim(p.name)) = lower(spec.canonical_name) THEN 0 ELSE 1 END,
                CASE WHEN m.google_product_id LIKE 'ga_%' THEN 0 ELSE 1 END,
                CASE WHEN m.id IS NOT NULL THEN 0 ELSE 1 END,
                p.created_at ASC NULLS LAST
            LIMIT 1;

            IF candidate IS NOT NULL THEN
                UPDATE public.credit_packages
                   SET product_code = spec.code,
                       name = spec.canonical_name,
                       price = spec.credits,
                       bonus_credits = 0,
                       sort_order = spec.sort_order,
                       active = TRUE,
                       updated_at = NOW()
                 WHERE id = candidate;
                chosen := candidate;
                reconciled_count := reconciled_count + 1;
            ELSE
                chosen := gen_random_uuid();
                INSERT INTO public.credit_packages (
                    id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at,
                    product_code, featured, toss_enabled, paypal_enabled, personal_link_enabled
                ) VALUES (
                    chosen, spec.canonical_name, spec.credits, spec.credits, 0, TRUE, spec.sort_order, NOW(), NOW(),
                    spec.code, FALSE, TRUE, TRUE, TRUE
                );
                inserted_count := inserted_count + 1;
            END IF;
        END IF;

        UPDATE public.credit_packages p
           SET active = FALSE,
               updated_at = NOW()
         WHERE p.credits = spec.credits
           AND p.id <> chosen
           AND p.product_code IS NULL
           AND p.active = TRUE
           AND (
                lower(btrim(p.name)) = lower(spec.canonical_name)
                OR EXISTS (
                    SELECT 1
                    FROM public.iap_store_products m
                    WHERE m.credit_package_id = p.id
                      AND COALESCE(m.google_product_id, '') LIKE 'ga_credits_%'
                )
           );
        GET DIAGNOSTICS touched = ROW_COUNT;
        deactivated_count := deactivated_count + touched;

        INSERT INTO public.iap_store_products (
            id, credit_package_id, google_product_id, apple_product_id,
            google_enabled, apple_enabled, sort_order, active, notes,
            created_at, updated_at,
            google_registration_status, apple_registration_status,
            price_example_15_usd, price_example_30_usd, target_price_basis
        )
        SELECT gen_random_uuid(), chosen, spec.code, spec.code,
               FALSE, FALSE, spec.sort_order, TRUE,
               'Consumable. Store sale stays off until an admin marks the store listing REGISTERED. Example prices are not store prices.',
               NOW(), NOW(),
               'UNREGISTERED', 'UNREGISTERED',
               spec.example15, spec.example30, 'UNCONFIRMED'
        WHERE NOT EXISTS (
            SELECT 1 FROM public.iap_store_products WHERE credit_package_id = chosen
        );

        UPDATE public.iap_store_products m
           SET google_product_id = spec.code,
               updated_at = NOW()
         WHERE m.credit_package_id = chosen
           AND m.google_product_id LIKE 'ga_%'
           AND NOT EXISTS (
                SELECT 1 FROM public.iap_store_receipts r
                WHERE r.channel = 'GOOGLE_PLAY'
                  AND r.store_product_id = m.google_product_id
           );

        UPDATE public.iap_store_products m
           SET apple_product_id = spec.code,
               updated_at = NOW()
         WHERE m.credit_package_id = chosen
           AND m.apple_product_id LIKE 'ga_%'
           AND NOT EXISTS (
                SELECT 1 FROM public.iap_store_receipts r
                WHERE r.channel = 'APPLE_IAP'
                  AND r.store_product_id = m.apple_product_id
           );

        UPDATE public.iap_store_products m
           SET google_product_id = COALESCE(m.google_product_id, spec.code),
               apple_product_id = COALESCE(m.apple_product_id, spec.code),
               price_example_15_usd = COALESCE(m.price_example_15_usd, spec.example15),
               price_example_30_usd = COALESCE(m.price_example_30_usd, spec.example30),
               updated_at = NOW()
         WHERE m.credit_package_id = chosen;
    END LOOP;

    RETURN jsonb_build_object(
        'inserted', inserted_count,
        'reconciled', reconciled_count,
        'deactivated', deactivated_count
    );
END;
$reconcile$;

SELECT public.reconcile_credit_catalog();

CREATE UNIQUE INDEX IF NOT EXISTS uq_iap_store_products_google_product
    ON public.iap_store_products (google_product_id)
    WHERE google_product_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_iap_store_products_apple_product
    ON public.iap_store_products (apple_product_id)
    WHERE apple_product_id IS NOT NULL;
