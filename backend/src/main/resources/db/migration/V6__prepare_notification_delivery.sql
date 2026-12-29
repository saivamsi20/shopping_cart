ALTER TABLE notification_outbox
    DROP CONSTRAINT notification_outbox_status_check;

ALTER TABLE notification_outbox
    ADD CONSTRAINT notification_outbox_status_check
        CHECK (status IN ('PENDING', 'PROCESSING', 'DELIVERED', 'FAILED', 'SUPPRESSED'));

DROP INDEX notification_outbox_delivery_idx;

CREATE INDEX notification_outbox_pending_delivery_idx
    ON notification_outbox (next_attempt_at, created_at, id)
    WHERE status = 'PENDING';

CREATE INDEX notification_outbox_processing_claim_idx
    ON notification_outbox (claimed_at)
    WHERE status = 'PROCESSING';

CREATE INDEX notification_outbox_failed_created_idx
    ON notification_outbox (created_at DESC, id)
    WHERE status = 'FAILED';

CREATE UNIQUE INDEX notification_outbox_event_aggregate_uidx
    ON notification_outbox (event_type, aggregate_type, aggregate_id);
