-- TEST/MOCK 결제 크레딧을 운영 실서비스 소비와 분리한다.
-- 기존 payment_orders / credit_transactions / user_credits 행은 삭제하지 않는다.

ALTER TABLE public.user_credits
    ADD COLUMN IF NOT EXISTS test_balance BIGINT NOT NULL DEFAULT 0;

ALTER TABLE public.credit_transactions
    ADD COLUMN IF NOT EXISTS ledger_environment VARCHAR(8),
    ADD COLUMN IF NOT EXISTS test_credit_amount BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN public.user_credits.test_balance IS
    'MOCK/TEST 결제로 지급되어 아직 환불·소비되지 않은 크레딧. 운영 useCredits 는 balance - test_balance 만 사용한다.';
COMMENT ON COLUMN public.credit_transactions.ledger_environment IS
    '결제 지급·환불 시점의 payment_orders.environment. NULL 은 가입 보상·관리자 지급 등 비결제 원장.';
COMMENT ON COLUMN public.credit_transactions.test_credit_amount IS
    '이 거래에 포함된 TEST/MOCK 크레딧. 지급은 양수, 환불·테스트 소비는 음수.';

UPDATE public.credit_transactions ct
SET ledger_environment = p.environment,
    test_credit_amount = CASE
        WHEN p.environment IN ('MOCK', 'TEST') THEN ct.amount
        ELSE 0
    END
FROM public.payment_orders p
WHERE ct.user_id = p.user_id
  AND ct.reference_id = p.order_no
  AND ct.reason = 'PACKAGE_PURCHASE'
  AND p.environment IS NOT NULL;

UPDATE public.credit_transactions ct
SET ledger_environment = p.environment,
    test_credit_amount = CASE
        WHEN p.environment IN ('MOCK', 'TEST') THEN ct.amount
        ELSE 0
    END
FROM public.payment_orders p
WHERE ct.user_id = p.user_id
  AND ct.type = 'REFUND'
  AND ct.reference_id LIKE p.order_no || '#refund#%'
  AND p.environment IS NOT NULL
  AND ct.ledger_environment IS NULL;

UPDATE public.credit_transactions ct
SET ledger_environment = p.environment,
    test_credit_amount = CASE
        WHEN p.environment IN ('MOCK', 'TEST') THEN ct.amount
        ELSE 0
    END
FROM public.iap_refund_events e
JOIN public.payment_orders p ON p.id = e.payment_order_id
WHERE ct.user_id = p.user_id
  AND ct.type = 'REFUND'
  AND ct.reference_id = 'IAP-REFUND-' || e.idempotency_key
  AND p.environment IS NOT NULL
  AND ct.ledger_environment IS NULL;

UPDATE public.user_credits uc
SET test_balance = LEAST(
        uc.balance,
        GREATEST(0, COALESCE((
            SELECT SUM(ct.test_credit_amount)
            FROM public.credit_transactions ct
            WHERE ct.user_id = uc.user_id
        ), 0))
    );

ALTER TABLE public.user_credits
    DROP CONSTRAINT IF EXISTS user_credits_test_balance_chk;
ALTER TABLE public.user_credits
    ADD CONSTRAINT user_credits_test_balance_chk
    CHECK (test_balance >= 0 AND test_balance <= balance);

ALTER TABLE public.credit_transactions
    DROP CONSTRAINT IF EXISTS credit_transactions_ledger_environment_chk;
ALTER TABLE public.credit_transactions
    ADD CONSTRAINT credit_transactions_ledger_environment_chk
    CHECK (ledger_environment IS NULL OR ledger_environment IN ('MOCK', 'TEST', 'LIVE'));
