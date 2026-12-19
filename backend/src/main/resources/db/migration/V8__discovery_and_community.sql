CREATE TABLE job_listings (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid REFERENCES users ON DELETE CASCADE,
    provider_id bigint UNIQUE,
    company varchar(160) NOT NULL, title varchar(180) NOT NULL,
    location varchar(160) NOT NULL, experience varchar(80) NOT NULL,
    remote boolean NOT NULL, url varchar(2048) NOT NULL, description varchar(12000) NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now(), expires_at timestamptz,
    CHECK ((user_id IS NULL) <> (provider_id IS NULL)),
    UNIQUE(user_id,url)
);
CREATE INDEX jobs_recent ON job_listings(updated_at DESC,id);
CREATE TABLE job_feed (
    singleton boolean PRIMARY KEY DEFAULT true CHECK(singleton),
    next_request timestamptz NOT NULL DEFAULT now(), refreshed_at timestamptz
);
INSERT INTO job_feed DEFAULT VALUES;
CREATE TABLE saved_jobs (
    user_id uuid REFERENCES users ON DELETE CASCADE,
    job_id uuid REFERENCES job_listings ON DELETE CASCADE,
    application_id uuid,
    PRIMARY KEY(user_id,job_id),
    FOREIGN KEY(user_id,application_id) REFERENCES job_applications(user_id,id) ON DELETE SET NULL (application_id)
);
CREATE INDEX saved_source ON saved_jobs(job_id);
CREATE INDEX saved_tracker ON saved_jobs(user_id,application_id);

CREATE TABLE community_content (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    kind varchar(10) NOT NULL CHECK(kind IN ('PROFILE','POST','COMMENT')),
    parent_id uuid REFERENCES community_content ON DELETE CASCADE,
    alias varchar(50), body varchar(2000) NOT NULL CHECK(btrim(body)<>''),
    hidden boolean NOT NULL DEFAULT false, created_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((kind='COMMENT') = (parent_id IS NOT NULL)),
    CHECK ((kind='PROFILE') = (alias IS NOT NULL))
);
CREATE UNIQUE INDEX community_profile ON community_content(user_id) WHERE kind='PROFILE';
CREATE UNIQUE INDEX community_alias ON community_content(lower(alias)) WHERE kind='PROFILE';
CREATE INDEX community_owner ON community_content(user_id,created_at DESC);
CREATE INDEX community_feed ON community_content(parent_id,kind,created_at DESC,id);
CREATE TABLE community_likes (
    user_id uuid REFERENCES users ON DELETE CASCADE,
    content_id uuid REFERENCES community_content ON DELETE CASCADE,
    PRIMARY KEY(user_id,content_id)
);
CREATE INDEX likes_by_content ON community_likes(content_id);
CREATE TABLE content_reports (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users ON DELETE CASCADE,
    content_id uuid NOT NULL REFERENCES community_content ON DELETE CASCADE,
    reason varchar(20) NOT NULL CHECK(reason IN ('SPAM','HARASSMENT','MISINFORMATION','PRIVACY','OTHER')),
    decision varchar(10) CHECK(decision IN ('HIDE','DISMISS')),
    created_at timestamptz NOT NULL DEFAULT now(), UNIQUE(user_id,content_id)
);
CREATE INDEX report_queue ON content_reports(decision,created_at,id);
CREATE INDEX reported_content ON content_reports(content_id);
CREATE TABLE community_limit (
    user_id uuid PRIMARY KEY REFERENCES users ON DELETE CASCADE,
    started_at timestamptz NOT NULL DEFAULT now(), attempts int NOT NULL DEFAULT 1
);
CREATE TABLE audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id uuid REFERENCES users ON DELETE SET NULL,
    action varchar(20) NOT NULL, target_id uuid NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_actor ON audit_logs(actor_id);
CREATE INDEX audit_timeline ON audit_logs(created_at DESC,id);
ALTER TABLE notification_preferences ADD COLUMN recommendations boolean NOT NULL DEFAULT true,
    ADD COLUMN community boolean NOT NULL DEFAULT true;
ALTER TABLE notifications DROP CONSTRAINT notifications_category_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_category_check CHECK
    (category IN ('INTERVIEW','APPLICATION','GOAL','LEARNING','ACCOUNT','RECOMMENDATION','COMMUNITY'));
