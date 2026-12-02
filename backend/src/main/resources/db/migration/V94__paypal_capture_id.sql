-- PayPal capture id for refunds (captures/{id}/refund). Existing rows stay null.

ALTER TABLE public.payment_orders
    ADD COLUMN IF NOT EXISTS paypal_capture_id VARCHAR(64);

COMMENT ON COLUMN public.payment_orders.paypal_capture_id IS
    'PayPal capture id after order capture. Used for refund API; distinct from payment_key (PayPal order id).';