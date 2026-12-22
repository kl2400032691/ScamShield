-- ============================================================================
-- ScamShield Database Schema (PostgreSQL 14+)
-- ============================================================================
-- Notes for interviews:
-- 1. We use UUID primary keys (gen_random_uuid()) instead of sequential
--    integers (1, 2, 3...) so users cannot easily guess another user's ID.
-- 2. Raw phone numbers, bank account numbers, and UPI IDs are NEVER stored.
--    Spring Boot masks them BEFORE saving into scans.masked_text.
-- 3. Uploaded screenshots (Phase 6) are NEVER stored in the DB or on disk.
-- 4. JSONB columns hold structured arrays (risky phrases, reasons, links)
--    so we keep the schema simple while still querying fast in PostgreSQL.
-- 5. In Phase 3, Spring Boot runs this exact schema as a Flyway migration
--    (V1__init.sql) with Hibernate ddl-auto=validate.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Table: users
-- Stores registered accounts with BCrypt password hashes (never plain text).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name          VARCHAR(120) NOT NULL,
    email              VARCHAR(255) NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    role               VARCHAR(20)  NOT NULL DEFAULT 'USER'
                           CHECK (role IN ('USER', 'ADMIN')),
    preferred_language VARCHAR(10)  NOT NULL DEFAULT 'en'
                           CHECK (preferred_language IN ('en', 'hi', 'te')),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- Table: scans
-- Stores each user's scan results using ONLY PII-masked text.
-- Deleting a user cascades and removes all of their scans.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS scans (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID             NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    input_type         VARCHAR(20)      NOT NULL DEFAULT 'TEXT'
                           CHECK (input_type IN ('TEXT', 'SCREENSHOT')),
    masked_text        TEXT             NOT NULL,
    detected_language  VARCHAR(10)      NOT NULL DEFAULT 'en',
    verdict            VARCHAR(20)      NOT NULL
                           CHECK (verdict IN ('SAFE', 'SUSPICIOUS', 'LIKELY_SCAM')),
    risk_score         INTEGER          NOT NULL
                           CHECK (risk_score >= 0 AND risk_score <= 100),
    ml_score           DOUBLE PRECISION NOT NULL
                           CHECK (ml_score >= 0.0 AND ml_score <= 1.0),
    rule_score         INTEGER          NOT NULL
                           CHECK (rule_score >= 0 AND rule_score <= 100),
    scam_type          VARCHAR(40)      NOT NULL,
    risky_phrases      JSONB            NOT NULL DEFAULT '[]'::jsonb,
    reasons            JSONB            NOT NULL DEFAULT '[]'::jsonb,
    next_steps         JSONB            NOT NULL DEFAULT '[]'::jsonb,
    link_findings      JSONB            NOT NULL DEFAULT '[]'::jsonb,
    ai_explanation     TEXT,
    ai_provider        VARCHAR(30)      NOT NULL DEFAULT 'NONE'
                           CHECK (ai_provider IN ('NONE', 'GEMINI')),
    pii_masked_count   INTEGER          NOT NULL DEFAULT 0
                           CHECK (pii_masked_count >= 0),
    model_version      VARCHAR(40)      NOT NULL,
    created_at         TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

-- Indexes for fast History pagination & Dashboard aggregations per user
CREATE INDEX IF NOT EXISTS idx_scans_user_created
    ON scans (user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_scans_user_verdict
    ON scans (user_id, verdict);

CREATE INDEX IF NOT EXISTS idx_scans_user_scam_type
    ON scans (user_id, scam_type);

-- ----------------------------------------------------------------------------
-- Table: scan_feedback
-- Stores "this result was wrong" reports submitted by the scan owner.
-- Reviewed by ADMIN users in Phase 6.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS scan_feedback (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    scan_id           UUID         NOT NULL REFERENCES scans(id) ON DELETE CASCADE,
    user_id           UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reported_verdict  VARCHAR(20)
                          CHECK (reported_verdict IS NULL OR reported_verdict IN ('SAFE', 'SUSPICIOUS', 'LIKELY_SCAM')),
    comment           VARCHAR(500),
    status            VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                          CHECK (status IN ('OPEN', 'REVIEWED', 'RESOLVED', 'DISMISSED')),
    admin_note        VARCHAR(500),
    reviewed_by       UUID REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at       TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    -- Prevent duplicate feedback spam for the same scan by the same user
    CONSTRAINT uq_feedback_scan_user UNIQUE (scan_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_feedback_status_created
    ON scan_feedback (status, created_at DESC);
