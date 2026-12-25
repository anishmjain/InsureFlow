-- V2__policy_number_sequence.sql
-- Hands out the numeric part of policy_number, e.g. 123 in POL-2026-000123.
-- Gaps are expected: a rolled-back issue does not give its number back.

CREATE SEQUENCE policy_number_seq;
