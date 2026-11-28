CREATE TABLE order_status_history (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    from_status VARCHAR(32) CHECK (from_status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'PAYMENT_FAILED')),
    to_status VARCHAR(32) NOT NULL CHECK (to_status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED', 'PAYMENT_FAILED')),
    changed_by_user_id UUID REFERENCES app_users (id) ON DELETE SET NULL,
    change_source VARCHAR(16) NOT NULL CHECK (change_source IN ('CUSTOMER', 'ADMIN', 'SYSTEM')),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX order_status_history_order_created_idx
    ON order_status_history (order_id, created_at, id);

INSERT INTO order_status_history (
    id, order_id, from_status, to_status, changed_by_user_id, change_source, created_at, updated_at
)
SELECT gen_random_uuid(), id, NULL, status, NULL, 'SYSTEM', created_at, created_at
FROM orders;

CREATE TABLE notification_outbox (
    id UUID PRIMARY KEY,
    event_type VARCHAR(80) NOT NULL,
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PROCESSING', 'DELIVERED', 'FAILED')),
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    claimed_at TIMESTAMPTZ,
    delivered_at TIMESTAMPTZ,
    last_error VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX notification_outbox_delivery_idx
    ON notification_outbox (status, next_attempt_at, created_at)
    WHERE status IN ('PENDING', 'FAILED');
CREATE INDEX notification_outbox_aggregate_idx
    ON notification_outbox (aggregate_type, aggregate_id, created_at);
