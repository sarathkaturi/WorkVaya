-- WORKVAYA Phase 3 Migration 003: Centralized Media Metadata & Privacy Constraints
-- Strictly metadata + private object storage keys. Zero image binaries stored in PostgreSQL.

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'media_purpose') THEN
    CREATE TYPE media_purpose AS ENUM (
      'PROFILE_AVATAR',
      'BUSINESS_LOGO',
      'PRODUCT_LISTING',
      'VEHICLE_CONDITION',
      'PROPERTY_TRAVEL',
      'WORKPLACE_JOB',
      'PORTFOLIO_ITEM',
      'COURSE_MATERIAL',
      'VENUE_EVENT',
      'SERVICE_BEFORE',
      'SERVICE_AFTER',
      'REPAIR_EVIDENCE',
      'DELIVERY_PICKUP',
      'DELIVERY_DROPOFF',
      'WORK_COMPLETION',
      'BOOKING_REFERENCE',
      'CHAT_ATTACHMENT',
      'INCIDENT_REPORT',
      'RETURN_DISPUTE',
      'VERIFICATION_DOC',
      'HEALTHCARE_PRIVATE'
    );
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'media_visibility') THEN
    CREATE TYPE media_visibility AS ENUM (
      'PUBLIC_PROFILE',
      'SCOPED_TRANSACTION',
      'PRIVATE_EVIDENCE',
      'RESTRICTED_DOCUMENT',
      'RESTRICTED_HEALTHCARE'
    );
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'media_status') THEN
    CREATE TYPE media_status AS ENUM (
      'PENDING',
      'ACTIVE',
      'QUARANTINED',
      'DELETED'
    );
  END IF;
END$$;

ALTER TABLE IF EXISTS users
  ADD COLUMN IF NOT EXISTS avatar_media_id TEXT;

CREATE TABLE IF NOT EXISTS media_assets (
  id                TEXT PRIMARY KEY,
  owner_id          TEXT NOT NULL,
  entity_ref        TEXT NOT NULL,
  purpose           media_purpose NOT NULL,
  visibility        media_visibility NOT NULL DEFAULT 'SCOPED_TRANSACTION',
  category_id       TEXT,
  storage_key       TEXT NOT NULL UNIQUE,
  optimized_key     TEXT,
  thumbnail_key     TEXT,
  original_name     TEXT NOT NULL,
  mime_type         TEXT NOT NULL CHECK (mime_type IN ('image/jpeg', 'image/png', 'image/webp')),
  size_bytes        INTEGER NOT NULL CHECK (size_bytes > 0 AND size_bytes <= 15728640),
  width_px          INTEGER NOT NULL DEFAULT 0 CHECK (width_px >= 0),
  height_px         INTEGER NOT NULL DEFAULT 0 CHECK (height_px >= 0),
  sha256_hash       CHAR(64) NOT NULL,
  idempotency_key   TEXT UNIQUE,
  ai_analysis_opt_in BOOLEAN NOT NULL DEFAULT FALSE,
  retention_until   TIMESTAMPTZ,
  status            media_status NOT NULL DEFAULT 'ACTIVE',
  created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at        TIMESTAMPTZ,

  -- Database-level privacy guardrail: sensitive evidence, docs, and healthcare can NEVER be PUBLIC_PROFILE.
  CONSTRAINT chk_sensitive_never_public CHECK (
    (purpose NOT IN ('INCIDENT_REPORT', 'RETURN_DISPUTE', 'DELIVERY_PICKUP', 'DELIVERY_DROPOFF')
      OR visibility = 'PRIVATE_EVIDENCE')
    AND (purpose <> 'VERIFICATION_DOC' OR visibility = 'RESTRICTED_DOCUMENT')
    AND (purpose <> 'HEALTHCARE_PRIVATE' OR visibility = 'RESTRICTED_HEALTHCARE')
  )
);

CREATE INDEX IF NOT EXISTS idx_media_owner_purpose ON media_assets (owner_id, purpose);
CREATE INDEX IF NOT EXISTS idx_media_entity_status ON media_assets (entity_ref, status);
CREATE INDEX IF NOT EXISTS idx_media_dedupe ON media_assets (owner_id, entity_ref, sha256_hash);
