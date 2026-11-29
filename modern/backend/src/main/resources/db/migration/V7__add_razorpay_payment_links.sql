ALTER TABLE payment_records
    ADD COLUMN provider_payment_id VARCHAR(200),
    ADD COLUMN checkout_url VARCHAR(2048),
    ADD COLUMN expires_at TIMESTAMPTZ;

ALTER TABLE payment_records
    DROP CONSTRAINT IF EXISTS payment_records_status_check;

ALTER TABLE payment_records
    ADD CONSTRAINT payment_records_status_check
        CHECK (status IN ('PENDING', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'REFUNDED', 'REFUND_REQUIRED'));

CREATE INDEX payment_records_expiry_idx
    ON payment_records (status, expires_at)
    WHERE status = 'PENDING';

CREATE UNIQUE INDEX payment_records_razorpay_link_uq
    ON payment_records (provider, provider_reference)
    WHERE provider = 'RAZORPAY' AND provider_reference IS NOT NULL;

CREATE UNIQUE INDEX payment_records_razorpay_payment_uq
    ON payment_records (provider, provider_payment_id)
    WHERE provider = 'RAZORPAY' AND provider_payment_id IS NOT NULL;

ALTER TABLE orders
    DROP CONSTRAINT IF EXISTS orders_status_check;

ALTER TABLE orders
    ADD CONSTRAINT orders_status_check
        CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'PAYMENT_FAILED', 'PAYMENT_REVIEW'));

ALTER TABLE order_status_history
    DROP CONSTRAINT IF EXISTS order_status_history_from_status_check;

ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_from_status_check
        CHECK (from_status IS NULL OR from_status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'PAYMENT_FAILED', 'PAYMENT_REVIEW'));

ALTER TABLE order_status_history
    DROP CONSTRAINT IF EXISTS order_status_history_to_status_check;

ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_to_status_check
        CHECK (to_status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'PAYMENT_FAILED', 'PAYMENT_REVIEW'));

CREATE TABLE payment_webhook_events (
    event_id VARCHAR(200) PRIMARY KEY,
    provider VARCHAR(80) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX payment_webhook_events_received_idx
    ON payment_webhook_events (received_at DESC);
