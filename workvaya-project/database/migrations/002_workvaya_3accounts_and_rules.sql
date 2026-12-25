-- WORKVAYA Migration 002: Enforce 3 Main Account Types, Configurable Service Engine & Business Rules
-- Strictly 3 account types: CUSTOMER, PARTNER, PLATFORM_STAFF

ALTER TABLE users
  ADD COLUMN IF NOT EXISTS account_type VARCHAR(24) NOT NULL DEFAULT 'CUSTOMER'
  CHECK (account_type IN ('CUSTOMER', 'PARTNER', 'PLATFORM_STAFF'));

CREATE TABLE IF NOT EXISTS partner_capabilities (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  capability VARCHAR(64) NOT NULL,
  approval_status VARCHAR(24) NOT NULL DEFAULT 'PENDING'
    CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
  expires_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (user_id, capability)
);

CREATE TABLE IF NOT EXISTS service_configs (
  category_id VARCHAR(48) PRIMARY KEY,
  pricing_models JSONB NOT NULL DEFAULT '["FIXED"]'::jsonb,
  requires_quote_approval BOOLEAN NOT NULL DEFAULT FALSE,
  allows_blackout_window BOOLEAN NOT NULL DEFAULT TRUE,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS business_rules (
  rule_key VARCHAR(64) PRIMARY KEY,
  label VARCHAR(160) NOT NULL,
  category_scope VARCHAR(48) NOT NULL,
  rule_value VARCHAR(120) NOT NULL,
  version INT NOT NULL DEFAULT 1,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  updated_by UUID REFERENCES users(id),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS consent_records (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  scope VARCHAR(32) NOT NULL CHECK (scope IN ('LOCATION', 'MARKETING', 'COMMUNICATION', 'SENSITIVE_DATA')),
  granted BOOLEAN NOT NULL DEFAULT FALSE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (user_id, scope)
);

CREATE TABLE IF NOT EXISTS document_renewals (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  document_title VARCHAR(160) NOT NULL,
  storage_ref VARCHAR(255) NOT NULL,
  expires_on DATE NOT NULL,
  status VARCHAR(24) NOT NULL CHECK (status IN ('VALID', 'EXPIRING_SOON', 'EXPIRED'))
);

CREATE TABLE IF NOT EXISTS reconciliation_records (
  id UUID PRIMARY KEY,
  transaction_ref VARCHAR(64) NOT NULL,
  gateway_ref VARCHAR(128) NOT NULL,
  status VARCHAR(24) NOT NULL CHECK (status IN ('MATCHED', 'MISMATCH', 'PENDING_WEBHOOK')),
  checked_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS price_change_approvals (
  id UUID PRIMARY KEY,
  booking_ref VARCHAR(64) NOT NULL,
  original_amount NUMERIC(12,2) NOT NULL,
  proposed_amount NUMERIC(12,2) NOT NULL,
  reason TEXT NOT NULL,
  status VARCHAR(24) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
