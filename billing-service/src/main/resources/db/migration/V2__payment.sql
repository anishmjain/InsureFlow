-- V2__payment.sql
-- Payments, always for one whole instalment. An invoice is now simply OPEN or CLOSED.

CREATE TABLE payment (
    payment_id     uuid          PRIMARY KEY,
    instalment_id  uuid          NOT NULL REFERENCES instalment (instalment_id),
    reference      varchar(64)   NOT NULL,
    amount         numeric(19,2) NOT NULL,
    paid_at        timestamptz   NOT NULL,

    -- The client sends the same reference when it retries, so a retry is never a second payment.
    CONSTRAINT payment_unique_reference UNIQUE (reference),
    -- True while an instalment is paid in full, in one go. Drop this to allow part payments.
    CONSTRAINT payment_one_per_instalment UNIQUE (instalment_id),
    CONSTRAINT payment_amount_positive CHECK (amount > 0)
);

ALTER TABLE invoice DROP CONSTRAINT invoice_status_check;
UPDATE invoice SET status = 'OPEN' WHERE status = 'PARTIALLY_PAID';
UPDATE invoice SET status = 'CLOSED' WHERE status = 'PAID';
ALTER TABLE invoice ADD CONSTRAINT invoice_status_check CHECK (status IN ('OPEN', 'CLOSED'));
