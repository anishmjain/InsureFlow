-- V4__outbox_event.sql
-- Messages waiting to be sent to Kafka. A row is written in the same transaction
-- as the change it describes, so both are saved or neither is.

CREATE TABLE outbox_event (
    event_id        uuid         PRIMARY KEY,
    aggregate_type  varchar(50)  NOT NULL,
    aggregate_id    varchar(64)  NOT NULL,
    event_type      varchar(50)  NOT NULL,
    payload         jsonb        NOT NULL,
    created_at      timestamptz  NOT NULL,
    published_at    timestamptz  -- NULL means not sent yet
);

-- Covers only unsent rows, so it stays small however large the table grows.
CREATE INDEX idx_outbox_event_unpublished ON outbox_event (created_at) WHERE published_at IS NULL;
