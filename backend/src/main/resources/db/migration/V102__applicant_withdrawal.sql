-- 지원자 자발 철회(t268u): 언제든 철회 가능. 모집 마감일(오디션 시간대, 마감일 당일 포함)까지는 전액 반환,
-- 이후에는 반환 없음. 반환은 오디션 취소와 같은 application_refunds 경로를 쓰고 사유만 구분한다.
ALTER TABLE public.applications DROP CONSTRAINT IF EXISTS applications_status_chk;
ALTER TABLE public.applications
  ADD CONSTRAINT applications_status_chk
  CHECK (status IN ('SUBMITTED','REVIEWING','ACCEPTED','REJECTED','WITHDRAWN'));

ALTER TABLE public.application_refunds
  ADD COLUMN IF NOT EXISTS refund_reason TEXT NOT NULL DEFAULT 'AUDITION_CANCEL';
ALTER TABLE public.application_refunds DROP CONSTRAINT IF EXISTS application_refunds_reason_chk;
ALTER TABLE public.application_refunds
  ADD CONSTRAINT application_refunds_reason_chk
  CHECK (refund_reason IN ('AUDITION_CANCEL','APPLICANT_WITHDRAWAL'));

-- 철회 원장: 지원서당 1행(멱등). 판정 근거(마감·시간대·이전 상태)를 함께 남긴다.
CREATE TABLE IF NOT EXISTS public.application_withdrawals (
    application_id   UUID PRIMARY KEY REFERENCES public.applications (id) ON DELETE CASCADE,
    audition_id      UUID NOT NULL REFERENCES public.auditions (id) ON DELETE CASCADE,
    applicant_id     UUID NOT NULL REFERENCES public.users (id),
    previous_status  TEXT NOT NULL,
    refund_eligible  BOOLEAN NOT NULL,
    deadline_at      TIMESTAMPTZ,
    audition_zone    TEXT NOT NULL,
    withdrawn_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_application_withdrawals_audition ON public.application_withdrawals (audition_id);
