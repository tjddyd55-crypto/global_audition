-- 재시도 불가 결제 오류를 본사 운영자가 사유와 함께 '확인 처리'할 수 있도록 기록 열만 추가한다.
-- 기존 오류 행, 주문, 지갑, 정산 행은 수정하거나 지우지 않는다.
SET search_path TO public;

ALTER TABLE public.payment_error_logs
    ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS resolved_by UUID,
    ADD COLUMN IF NOT EXISTS resolution_reason VARCHAR(400);
