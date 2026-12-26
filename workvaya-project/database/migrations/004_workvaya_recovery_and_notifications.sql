-- WORKVAYA Migration 004: Account Recovery, OTP Challenges & Notification Infrastructure
-- Never stores plaintext passwords, plaintext OTPs, or plaintext reset tokens.

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'otp_purpose') THEN
    CREATE TYPE otp_purpose AS ENUM ('EMAIL_VERIFY', 'PHONE_VERIFY', 'LOGIN_OTP', 'PASSWORD_RESET');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'notification_channel') THEN
    CREATE TYPE notification_channel AS ENUM ('EMAIL', 'SMS', 'PUSH', 'IN_APP');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'delivery_status') THEN
    CREATE TYPE delivery_status AS ENUM ('QUEUED', 'SENT', 'DELIVERED', 'FAILED', 'SKIPPED_UNCONFIGURED');
  END IF;
END$$;

ALTER TABLE IF EXISTS users
  ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS phone_verified_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMPTZ;

CREATE TABLE IF NOT EXISTS otp_challenges (
  id              TEXT PRIMARY KEY,
  user_id         TEXT REFERENCES users(id) ON DELETE CASCADE,
  channel         notification_channel NOT NULL,
  purpose         otp_purpose NOT NULL,
  recipient       TEXT NOT NULL,
  code_hash       TEXT NOT NULL,
  attempt_count   INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
  max_attempts    INTEGER NOT NULL DEFAULT 5 CHECK (max_attempts BETWEEN 1 AND 10),
  consumed_at     TIMESTAMPTZ,
  invalidated_at  TIMESTAMPTZ,
  expires_at      TIMESTAMPTZ NOT NULL,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_otp_channel CHECK (channel IN ('EMAIL', 'SMS'))
);

CREATE INDEX IF NOT EXISTS idx_otp_recipient_purpose ON otp_challenges (recipient, purpose, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_otp_user_purpose ON otp_challenges (user_id, purpose);

CREATE TABLE IF NOT EXISTS password_reset_tokens (
  id              TEXT PRIMARY KEY,
  user_id         TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  channel         notification_channel NOT NULL,
  token_hash      TEXT NOT NULL UNIQUE,
  used_at         TIMESTAMPTZ,
  invalidated_at  TIMESTAMPTZ,
  expires_at      TIMESTAMPTZ NOT NULL,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_pwd_reset_user ON password_reset_tokens (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS in_app_notifications (
  id          TEXT PRIMARY KEY,
  user_id     TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  order_ref   TEXT,
  event_type  TEXT NOT NULL,
  title       TEXT NOT NULL,
  body        TEXT NOT NULL,
  is_read     BOOLEAN NOT NULL DEFAULT FALSE,
  read_at     TIMESTAMPTZ,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_in_app_user_read ON in_app_notifications (user_id, is_read, created_at DESC);

CREATE TABLE IF NOT EXISTS notification_preferences (
  id                   TEXT PRIMARY KEY,
  user_id              TEXT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
  email_orders         BOOLEAN NOT NULL DEFAULT TRUE,
  email_reminders      BOOLEAN NOT NULL DEFAULT TRUE,
  email_announcements  BOOLEAN NOT NULL DEFAULT FALSE,
  sms_orders           BOOLEAN NOT NULL DEFAULT TRUE,
  push_orders          BOOLEAN NOT NULL DEFAULT TRUE,
  push_reminders       BOOLEAN NOT NULL DEFAULT TRUE,
  in_app_all           BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS notification_logs (
  id                  TEXT PRIMARY KEY,
  user_id             TEXT REFERENCES users(id) ON DELETE SET NULL,
  order_ref           TEXT,
  channel             notification_channel NOT NULL,
  provider            TEXT NOT NULL,
  event_type          TEXT NOT NULL,
  recipient_masked    TEXT NOT NULL,
  subject             TEXT,
  status              delivery_status NOT NULL DEFAULT 'QUEUED',
  attempts            INTEGER NOT NULL DEFAULT 1 CHECK (attempts >= 1),
  last_error          TEXT,
  provider_message_id TEXT,
  created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notif_logs_user ON notification_logs (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notif_logs_status ON notification_logs (status, channel);
