ALTER TABLE public.content_translation_attempts
    ADD COLUMN IF NOT EXISTS reserved_billed_characters INTEGER;

COMMENT ON COLUMN public.content_translation_attempts.reserved_billed_characters IS
    'In-flight provider call: counts toward quota until finish sets billed_characters and clears this column.';

CREATE INDEX IF NOT EXISTS idx_content_translation_attempts_quota_chars
    ON public.content_translation_attempts (started_at)
    WHERE reserved_billed_characters IS NOT NULL OR billed_characters IS NOT NULL;