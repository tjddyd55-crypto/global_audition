CREATE TABLE IF NOT EXISTS public.platform_translation_quota_policy (
    id SMALLINT PRIMARY KEY CHECK (id = 1),
    auto_translation_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    global_daily_billed_characters BIGINT NOT NULL DEFAULT 0,
    global_monthly_billed_characters BIGINT NOT NULL DEFAULT 0,
    user_daily_billed_characters BIGINT NOT NULL DEFAULT 0,
    user_monthly_billed_characters BIGINT NOT NULL DEFAULT 0,
    agency_daily_billed_characters BIGINT NOT NULL DEFAULT 0,
    agency_monthly_billed_characters BIGINT NOT NULL DEFAULT 0,
    audition_force_cooldown_seconds INTEGER NOT NULL DEFAULT 0,
    audition_force_max_per_day INTEGER NOT NULL DEFAULT 0,
    agency_force_max_per_day INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_by UUID
);

COMMENT ON TABLE public.platform_translation_quota_policy IS
    '슈퍼관리자 번역 할당량. 적용값은 min(행 값, app.translation.queue env 상한). 0=무제한(Dev).';

INSERT INTO public.platform_translation_quota_policy (id)
VALUES (1)
ON CONFLICT (id) DO NOTHING;