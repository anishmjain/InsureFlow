-- Runs once, on first start of the Postgres container only.
-- Two databases, one per service. billing-service has no credentials for
-- policy_db and vice versa is enforced only by discipline at this scale --
-- see docs/100 - Architecture Decision Log.md, decision #4.

CREATE DATABASE policy_db;
CREATE DATABASE billing_db;

-- Used only by the automated tests, so they never touch real invoices.
CREATE DATABASE billing_test;
