-- Incremental V1 migration: Digital ID QR verification, privacy opt-in,
-- identity verification timestamp, and concurrency-safe display ID sequence.
-- Preserves all existing tables, rows, users, workvaya_ids, and relationships.

CREATE SEQUENCE IF NOT EXISTS "workvaya_display_id_seq" START WITH 1 INCREMENT BY 1;

ALTER TABLE "users"
  ADD COLUMN IF NOT EXISTS "public_verify_token" TEXT,
  ADD COLUMN IF NOT EXISTS "public_verify_revoked_at" TIMESTAMP(3),
  ADD COLUMN IF NOT EXISTS "customer_public_opt_in" BOOLEAN NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS "identity_verified_at" TIMESTAMP(3),
  ADD COLUMN IF NOT EXISTS "avatar_url" TEXT NOT NULL DEFAULT '';

CREATE UNIQUE INDEX IF NOT EXISTS "users_public_verify_token_key"
  ON "users"("public_verify_token");
