-- Consent applies only to processing on this machine. A new grant cannot inherit old work.
CREATE TABLE ai_consent (
    user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    grant_id uuid NOT NULL DEFAULT gen_random_uuid(),
    granted_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, grant_id)
);

-- Each reservation is committed before model work. No prompts or provider output here.
CREATE TABLE ai_usage (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    operation text NOT NULL CHECK (operation IN ('INDEX','SEARCH','GENERATE')),
    reserved_tokens integer NOT NULL CHECK (reserved_tokens > 0),
    started_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    outcome text NOT NULL DEFAULT 'PENDING'
        CHECK (outcome IN ('PENDING','SUCCESS','FAILED','TIMEOUT','BUSY','INVALID','LIMITED'))
);
CREATE INDEX ai_usage_owner_time ON ai_usage(user_id, started_at DESC);
