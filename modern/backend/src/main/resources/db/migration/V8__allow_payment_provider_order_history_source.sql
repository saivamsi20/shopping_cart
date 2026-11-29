ALTER TABLE order_status_history
    DROP CONSTRAINT IF EXISTS order_status_history_change_source_check;

ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_change_source_check
        CHECK (change_source IN ('CUSTOMER', 'ADMIN', 'SYSTEM', 'PAYMENT_PROVIDER'));
