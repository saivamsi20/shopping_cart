ALTER TABLE orders
    ADD COLUMN cart_id UUID REFERENCES carts (id),
    ADD COLUMN inventory_reservation_id UUID,
    ADD COLUMN checkout_fingerprint VARCHAR(64);

CREATE INDEX orders_cart_idx ON orders (cart_id);
CREATE INDEX orders_inventory_reservation_idx ON orders (inventory_reservation_id);
