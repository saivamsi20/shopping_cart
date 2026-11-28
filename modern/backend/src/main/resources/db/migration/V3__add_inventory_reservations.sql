INSERT INTO inventory (product_id, quantity_on_hand, quantity_reserved, version, updated_at)
SELECT id, 0, 0, 0, CURRENT_TIMESTAMP
FROM products
ON CONFLICT (product_id) DO NOTHING;

CREATE TABLE inventory_reservations (
    id UUID PRIMARY KEY,
    reservation_id UUID NOT NULL,
    product_id UUID NOT NULL REFERENCES inventory (product_id) ON DELETE CASCADE,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'RELEASED', 'CONSUMED', 'EXPIRED')),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (reservation_id, product_id)
);

CREATE INDEX inventory_reservations_expiry_idx
    ON inventory_reservations (expires_at, product_id)
    WHERE status = 'ACTIVE';

CREATE INDEX inventory_reservations_group_idx
    ON inventory_reservations (reservation_id, product_id);
