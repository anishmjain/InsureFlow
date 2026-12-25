-- V1__policy.sql
-- The policy aggregate. Holds both quotes and issued policies.

CREATE TABLE policy (
                        policy_id          uuid          PRIMARY KEY,
                        policy_number      varchar(25)   UNIQUE,
                        customer_id        varchar(64)   NOT NULL,
                        product_code       varchar(25)   NOT NULL,
                        status             varchar(20)   NOT NULL,
                        inception_date     date,
                        expiry_date        date,
                        premium_amount     numeric(19,2) NOT NULL,
                        premium_currency   char(3)       NOT NULL,
                        payment_frequency  varchar(20)   NOT NULL,
                        created_at         timestamptz   NOT NULL DEFAULT now(),
                        updated_at         timestamptz   NOT NULL DEFAULT now(),

                        CONSTRAINT policy_status_check
                            CHECK (status IN ('QUOTED', 'ISSUED', 'LAPSED', 'CANCELLED', 'EXPIRED')),

                        CONSTRAINT policy_payment_frequency_check
                            CHECK (payment_frequency IN ('MONTHLY', 'QUARTERLY', 'ANNUAL')),

                        CONSTRAINT policy_premium_non_negative
                            CHECK (premium_amount >= 0),

                        CONSTRAINT policy_expiry_after_inception
                            CHECK (expiry_date IS NULL OR inception_date IS NULL OR expiry_date > inception_date),

                        CONSTRAINT policy_issued_has_number
                            CHECK (status <> 'ISSUED' OR policy_number IS NOT NULL)
);

CREATE INDEX idx_policy_customer_id ON policy (customer_id);




