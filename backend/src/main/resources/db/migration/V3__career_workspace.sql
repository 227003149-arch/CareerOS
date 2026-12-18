CREATE TABLE resume_series (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    last_version integer NOT NULL DEFAULT 1 CHECK (last_version > 0),
    UNIQUE (user_id, id)
);

CREATE TABLE resumes (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    series_id uuid NOT NULL,
    version integer NOT NULL CHECK (version > 0),
    name varchar(120) NOT NULL CHECK (btrim(name) <> ''),
    is_default boolean NOT NULL,
    size_bytes integer NOT NULL CHECK (size_bytes BETWEEN 1 AND 2097152),
    sha256 char(64) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, id),
    UNIQUE (user_id, series_id, version),
    FOREIGN KEY (user_id, series_id) REFERENCES resume_series(user_id, id) ON DELETE CASCADE
);
CREATE INDEX resumes_timeline ON resumes(user_id, created_at DESC, id);
CREATE UNIQUE INDEX resumes_one_default ON resumes(user_id) WHERE is_default;

-- Account deletion and individual version deletion share a durable cleanup queue.
CREATE TABLE pending_file_deletions (
    object_id uuid PRIMARY KEY,
    queued_at timestamptz NOT NULL DEFAULT now()
);
CREATE FUNCTION enqueue_resume_deletion() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO pending_file_deletions(object_id) VALUES (OLD.id) ON CONFLICT DO NOTHING;
    RETURN OLD;
END $$;
CREATE TRIGGER resume_cleanup AFTER DELETE ON resumes
    FOR EACH ROW EXECUTE FUNCTION enqueue_resume_deletion();

CREATE TABLE job_applications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    company varchar(160) NOT NULL CHECK (btrim(company) <> ''),
    job_title varchar(180) NOT NULL CHECK (btrim(job_title) <> ''),
    description text,
    job_url varchar(2048),
    location varchar(160),
    employment_type varchar(60),
    applied_on date,
    deadline date,
    salary varchar(120),
    source varchar(120),
    status varchar(16) NOT NULL CHECK (status IN
        ('SAVED','APPLIED','SHORTLISTED','INTERVIEW','OFFERED','REJECTED','WITHDRAWN')),
    notes text,
    resume_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, id),
    FOREIGN KEY (user_id, resume_id) REFERENCES resumes(user_id, id) ON DELETE SET NULL (resume_id)
);
CREATE INDEX applications_board ON job_applications(user_id, status, updated_at DESC, id);
CREATE INDEX applications_deadline ON job_applications(user_id, deadline);
CREATE INDEX applications_resume ON job_applications(user_id, resume_id);
CREATE INDEX applications_recent ON job_applications(user_id, updated_at DESC, id);

CREATE TABLE application_status_history (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL,
    application_id uuid NOT NULL,
    status varchar(16) NOT NULL CHECK (status IN
        ('SAVED','APPLIED','SHORTLISTED','INTERVIEW','OFFERED','REJECTED','WITHDRAWN')),
    changed_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    FOREIGN KEY (user_id, application_id) REFERENCES job_applications(user_id, id) ON DELETE CASCADE
);
CREATE INDEX history_by_application ON application_status_history(user_id, application_id, changed_at DESC);
CREATE INDEX history_activity ON application_status_history(user_id, changed_at DESC);

CREATE TABLE interviews (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL,
    application_id uuid NOT NULL,
    starts_at timestamptz NOT NULL,
    time_zone varchar(80) NOT NULL,
    round varchar(100) NOT NULL,
    type varchar(80) NOT NULL,
    meeting_url varchar(2048),
    status varchar(16) NOT NULL CHECK (status IN ('SCHEDULED','COMPLETED','CANCELLED','NO_SHOW')),
    preparation_notes text,
    feedback text,
    result varchar(120),
    reminder_minutes integer CHECK (reminder_minutes BETWEEN 1 AND 10080),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (user_id, application_id) REFERENCES job_applications(user_id, id) ON DELETE CASCADE
);
CREATE INDEX interviews_application ON interviews(user_id, application_id);
CREATE INDEX interviews_calendar ON interviews(user_id, starts_at, id);

CREATE TABLE skills (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    name varchar(120) NOT NULL,
    category varchar(100) NOT NULL,
    proficiency varchar(16) NOT NULL CHECK (proficiency IN ('BEGINNER','INTERMEDIATE','ADVANCED')),
    progress integer NOT NULL CHECK (progress BETWEEN 0 AND 100),
    target_date date,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, id)
);
CREATE UNIQUE INDEX skills_name ON skills(user_id, lower(name));
CREATE INDEX skills_timeline ON skills(user_id, updated_at DESC, id);

CREATE TABLE skill_resources (
    user_id uuid NOT NULL,
    skill_id uuid NOT NULL,
    url varchar(2048) NOT NULL,
    PRIMARY KEY (user_id, skill_id, url),
    FOREIGN KEY (user_id, skill_id) REFERENCES skills(user_id, id) ON DELETE CASCADE
);
CREATE TABLE skill_roles (
    user_id uuid NOT NULL,
    skill_id uuid NOT NULL,
    role_name varchar(120) NOT NULL,
    PRIMARY KEY (user_id, skill_id, role_name),
    FOREIGN KEY (user_id, skill_id) REFERENCES skills(user_id, id) ON DELETE CASCADE
);
CREATE INDEX required_skills ON skill_roles(user_id, lower(role_name));

CREATE TABLE career_goals (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    title varchar(180) NOT NULL,
    category varchar(100) NOT NULL,
    priority varchar(8) NOT NULL CHECK (priority IN ('LOW','MEDIUM','HIGH')),
    deadline date,
    progress integer NOT NULL CHECK (progress BETWEEN 0 AND 100),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, id)
);
CREATE INDEX goals_deadline ON career_goals(user_id, deadline);
CREATE INDEX goals_recent ON career_goals(user_id, updated_at DESC, id);
CREATE TABLE goal_milestones (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL,
    goal_id uuid NOT NULL,
    title varchar(180) NOT NULL,
    completed boolean NOT NULL DEFAULT false,
    position integer NOT NULL CHECK (position >= 0),
    UNIQUE (user_id, goal_id, position),
    FOREIGN KEY (user_id, goal_id) REFERENCES career_goals(user_id, id) ON DELETE CASCADE
);

CREATE TABLE notification_preferences (
    user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    time_zone varchar(80) NOT NULL DEFAULT 'UTC',
    interviews boolean NOT NULL DEFAULT true,
    applications boolean NOT NULL DEFAULT true,
    goals boolean NOT NULL DEFAULT true,
    learning boolean NOT NULL DEFAULT true,
    account_events boolean NOT NULL DEFAULT true
);
CREATE TABLE notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    category varchar(24) NOT NULL CHECK (category IN ('INTERVIEW','APPLICATION','GOAL','LEARNING','ACCOUNT')),
    source_id uuid NOT NULL,
    message text NOT NULL,
    event_key text NOT NULL,
    read_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, event_key)
);
CREATE INDEX notification_inbox ON notifications(user_id, created_at DESC, id);
CREATE INDEX notification_unread ON notifications(user_id) WHERE read_at IS NULL;
