CREATE TABLE user_profiles (
    user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    full_name varchar(100) NOT NULL,
    education varchar(120), college varchar(150), graduation_year integer CHECK (graduation_year BETWEEN 1900 AND 2100),
    interests varchar(500), preferred_roles varchar(300), location varchar(120),
    experience varchar(80), technical_skills varchar(500),
    github varchar(300), linkedin varchar(300), portfolio varchar(300),
    picture text CHECK (length(picture) <= 180000)
);

CREATE TABLE action_tokens (
    digest text PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    purpose text NOT NULL CHECK (purpose IN ('verify','reset','email')),
    new_email varchar(254),
    expires_at timestamptz NOT NULL,
    UNIQUE(user_id, purpose)
);

CREATE TABLE sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX sessions_user ON sessions(user_id);

CREATE TABLE refresh_tokens (
    digest text PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES sessions ON DELETE CASCADE,
    used boolean NOT NULL DEFAULT false
);
CREATE INDEX refresh_session ON refresh_tokens(session_id);
