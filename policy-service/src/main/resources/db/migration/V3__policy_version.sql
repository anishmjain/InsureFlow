-- V3__policy_version.sql
-- Optimistic lock: Hibernate raises this on every update, and an update only
-- succeeds if the version is still the one that was read.

ALTER TABLE policy ADD COLUMN version bigint NOT NULL DEFAULT 0;
