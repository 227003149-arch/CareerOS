# PostgreSQL design

M2 adds user_profiles, sessions, refresh_tokens and action_tokens to users and Flyway history. [V2](../backend/src/main/resources/db/migration/V2__identity.sql) defines the implemented constraints. Profiles share the user primary key. Each session is a refresh family. Its child tokens use digests as keys. Action codes are replaced per user and purpose and deleted on use. [V1](../backend/src/main/resources/db/migration/V1__create_users.sql) is authoritative. The remaining relationships are the target design. Every independent row has a UUID primary key and creation timestamp. Mutable rows track updated_at. Use timestamptz for instants, date for calendar deadlines and an IANA zone for scheduled local events. Fields are required except where marked optional. Index all referencing keys.

```mermaid
erDiagram
  USERS ||--o| USER_PROFILES : owns
  USERS ||--o{ SESSIONS : owns
  SESSIONS ||--o{ REFRESH_TOKENS : rotates
  USERS ||--o{ ACTION_TOKENS : verifies
  USERS ||--o{ JOB_APPLICATIONS : tracks
  JOB_APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : records
  JOB_APPLICATIONS ||--o{ INTERVIEWS : schedules
  USERS ||--o{ RESUMES : owns
  RESUMES |o--o{ JOB_APPLICATIONS : attached
  USERS ||--o{ SKILLS : studies
  USERS ||--o{ CAREER_GOALS : sets
  CAREER_GOALS ||--o{ GOAL_MILESTONES : contains
  USERS ||--o{ SAVED_JOBS : saves
  JOB_LISTINGS ||--o{ SAVED_JOBS : references
  USERS ||--o{ LEARNING_ROADMAPS : follows
  LEARNING_ROADMAPS ||--o{ ROADMAP_ITEMS : orders
  RESUMES ||--o{ AI_RESUME_ANALYSES : informs
  USERS ||--o{ AI_INTERVIEW_SESSIONS : practices
  AI_INTERVIEW_SESSIONS ||--o{ AI_INTERVIEW_QUESTIONS : contains
  USERS ||--o{ AI_CHAT_SESSIONS : starts
  AI_CHAT_SESSIONS ||--o{ AI_CHAT_MESSAGES : contains
  USERS ||--o{ DOCUMENT_SOURCES : owns
  DOCUMENT_SOURCES ||--o{ DOCUMENT_EMBEDDINGS : chunks
  USERS ||--o{ AI_USAGE : consumes
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o{ NOTIFICATION_PREFERENCES : selects
  USERS ||--o{ COMMUNITY_POSTS : publishes
  COMMUNITY_POSTS ||--o{ COMMUNITY_COMMENTS : receives
  COMMUNITY_POSTS ||--o{ COMMUNITY_LIKES : receives
  USERS ||--o{ CONTENT_REPORTS : submits
  USERS |o--o{ AUDIT_LOGS : acts
```

## Keys and invariants

| Group | Design |
| --- | --- |
| Identity | users.email unique on lower(email), role and status checks. Profiles use user_id as PK/FK. Separate private education and profile links from opt-in public fields. Refresh digests track usage. Session expiry is absolute and revocation deletes the family. Verification, address change and reset share action_tokens with purpose, unique digest and expiry. Redeem atomically by purpose. |
| Tracking | job_applications stores owner, company, title, status, dates, optional salary range and resume. Index (user_id,status,updated_at,id). Append status changes in the same transaction. interviews links by application and stores round, starts_at, zone and outcome. Index (user_id,starts_at). |
| Resumes | Immutable version rows with unique (user_id,series_id,version), unique private object key, MIME, size, checksum and a partial unique default per user. No file bytes. Composite FKs on (user_id,id) prevent attachments across owners. Unlink before deletion. |
| Learning | skills unique per owner and normalized name. Store proficiency, learning state and progress constrained to 0–100. Child resources reference skill. Goals have priority, deadline and ordered milestones. Roadmap items unique by (roadmap_id,position). |
| Jobs | Listings keyed by source and external ID, private imports scoped to owner. saved_jobs unique per owner/listing. Keep application snapshot when a listing expires. |
| AI | Analysis references resume version, model, method and validated output. Questions/messages unique per session and sequence. Explicit owner-scoped source links, version, model, chunk ordinal and vector. Choose dimensions with embedding provider. Index owner and source before similarity tuning. Usage uniquely keyed by owner, UTC day and operation with atomic quota reservation. |
| Messaging | Preferences keyed by owner, event type and channel. Deduplicate notifications by owner and event key. Index unread by user and creation time. |
| Community | Author FKs on posts and comments. Likes unique per user/post. Reports require exactly one post or comment FK, reporter and moderation state. Audit records retain action, timestamp and pseudonymous target with nullable actor. |

Cascade disposable children such as tokens and chunks. Restrict cross-feature deletion until references are safely detached. For account deletion revoke access, remove private objects with idempotent retries, then purge owned rows and anonymize retained audit records. Never cascade from a shared listing to application history. Validate deletion, pagination and cross-user isolation with real PostgreSQL fixtures per module.
