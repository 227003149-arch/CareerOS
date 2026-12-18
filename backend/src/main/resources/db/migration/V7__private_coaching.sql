CREATE TABLE coaching_records (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL,
    grant_id uuid NOT NULL,
    resume_id uuid,
    kind text NOT NULL CHECK (kind IN ('REVIEW','ATS','GAPS','PRACTICE','PLAN','CHAT')),
    title varchar(250) NOT NULL,
    revision integer NOT NULL DEFAULT 0 CHECK (revision >= 0),
    body jsonb NOT NULL CHECK (jsonb_typeof(body)='object'),
    updated_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (user_id,grant_id) REFERENCES ai_consent(user_id,grant_id) ON DELETE CASCADE,
    FOREIGN KEY (user_id,resume_id) REFERENCES resumes(user_id,id) ON DELETE CASCADE
);
CREATE INDEX coaching_history ON coaching_records(user_id,kind,updated_at DESC,id);
CREATE INDEX coaching_source ON coaching_records(user_id,resume_id);
