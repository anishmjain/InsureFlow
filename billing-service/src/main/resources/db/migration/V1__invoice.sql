-- V1__invoice.sql
-- One invoice per policy, split into instalments, plus the record of handled events.

CREATE TABLE invoice (
    invoice_id     uuid          PRIMARY KEY,
    policy_number  varchar(25)   NOT NULL,
    total_amount   numeric(19,2) NOT NULL,
    currency       char(3)       NOT NULL,
    status         varchar(20)   NOT NULL,
    issued_at      timestamptz   NOT NULL,
    version        bigint        NOT NULL,

    -- The last line of defence against billing a policy twice, whatever the cause.
    CONSTRAINT invoice_one_per_policy UNIQUE (policy_number),
    CONSTRAINT invoice_total_non_negative CHECK (total_amount >= 0),
    CONSTRAINT invoice_status_check CHECK (status IN ('OPEN', 'PARTIALLY_PAID', 'PAID'))
);

CREATE TABLE instalment (
    instalment_id  uuid          PRIMARY KEY,
    invoice_id     uuid          NOT NULL REFERENCES invoice (invoice_id),
    sequence_no    int           NOT NULL,
    due_date       date          NOT NULL,
    amount         numeric(19,2) NOT NULL,
    status         varchar(20)   NOT NULL,
    paid_at        timestamptz,

    -- Also serves as the index for finding an invoice's instalments.
    CONSTRAINT instalment_unique_sequence UNIQUE (invoice_id, sequence_no),
    CONSTRAINT instalment_amount_non_negative CHECK (amount >= 0),
    CONSTRAINT instalment_status_check CHECK (status IN ('DUE', 'PAID', 'OVERDUE', 'LAPSE_CANDIDATE'))
);

-- Events already handled. Written in the same transaction as the invoice.
CREATE TABLE processed_event (
    event_id     uuid         PRIMARY KEY,
    event_type   varchar(50)  NOT NULL,
    consumed_at  timestamptz  NOT NULL
);
