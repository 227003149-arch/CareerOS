# PostgreSQL design

M2 adds user_profiles, sessions, refresh_tokens and action_tokens to users and Flyway history. [V2](../backend/src/main/resources/db/migration/V2__identity.sql) defines the implemented constraints. Profiles share the user primary key. Each session is a refresh family. Its child tokens use digests as keys. Action codes are replaced per user and purpose and deleted on use. [V1](../backend/src/main/resources/db/migration/V1__create_users.sql) is authoritative. [V3](../backend/src/main/resources/db/migration/V3__career_workspace.sql) adds tracking, interviews, skill links and roles, goal milestones, résumé versions, deletion queue, inbox and preferences. [V4](../backend/src/main/resources/db/migration/V4__workspace_views.sql) defines the read views for deadlines and recent activity. [V5](../backend/src/main/resources/db/migration/V5__ai_controls.sql) adds local consent grants and attempt history. [V6](../backend/src/main/resources/db/vector/V6__resume_vectors.sql) adds the extension and 512-dimensional résumé passages for the vector profile. [V7](../backend/src/main/resources/db/migration/V7__private_coaching.sql) adds owner-scoped coaching history to both profiles. [V8](../backend/src/main/resources/db/migration/V8__discovery_and_community.sql) adds discovery, community, moderation and notification preferences. [V9](../backend/src/main/resources/db/migration/V9__enforce_workspace_boundaries.sql) enforces the audience of bookmarks and the kind of parent for replies and likes. Use timestamptz for instants, date for calendar deadlines and an IANA zone for scheduled local events. Fields are required except where marked optional. Index all referencing keys.

```mermaid
erDiagram
  USERS ||--o| USER_PROFILES : owns
  USERS ||--o{ SESSIONS : owns
  SESSIONS ||--o{ REFRESH_TOKENS : rotates
  USERS ||--o{ ACTION_TOKENS : verifies
  USERS ||--o{ JOB_APPLICATIONS : tracks
  JOB_APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : records
  JOB_APPLICATIONS ||--o{ INTERVIEWS : schedules
  USERS ||--o{ RESUME_SERIES : owns
  RESUME_SERIES ||--o{ RESUMES : versions
  RESUMES |o--o{ JOB_APPLICATIONS : attached
  USERS ||--o{ SKILLS : studies
  SKILLS ||--o{ SKILL_RESOURCES : links
  SKILLS ||--o{ SKILL_ROLES : required_for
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
  USERS ||--o| AI_CONSENT : grants
  AI_CONSENT ||--o{ DOCUMENT_EMBEDDINGS : permits
  RESUMES ||--o{ DOCUMENT_EMBEDDINGS : chunks
  USERS ||--o{ AI_USAGE : consumes
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o| NOTIFICATION_PREFERENCES : selects
  USERS |o--o{ JOB_LISTINGS : imports
  JOB_APPLICATIONS |o--o| SAVED_JOBS : tracks
  USERS ||--o{ COMMUNITY_CONTENT : publishes
  COMMUNITY_CONTENT |o--o{ COMMUNITY_CONTENT : receives
  COMMUNITY_CONTENT ||--o{ COMMUNITY_LIKES : receives
  COMMUNITY_CONTENT ||--o{ CONTENT_REPORTS : concerns
  USERS ||--o{ CONTENT_REPORTS : submits
  USERS |o--o{ AUDIT_LOGS : acts
```

## Keys and invariants

| Group | Design |
| --- | --- |
| Identity | users.email unique on lower(email), role and status checks. Profiles use user_id as PK/FK. Separate private education and profile links from opt-in public fields. Refresh digests track usage. Session expiry is absolute and revocation deletes the family. Verification, address change and reset share action_tokens with purpose, unique digest and expiry. Redeem atomically by purpose. |
| Tracking | job_applications stores owner, company, title, status, dates, optional salary text and resume. Index (user_id,status,updated_at,id). Append status changes in the same transaction. interviews links by application and stores round, starts_at, zone and outcome. Index (user_id,starts_at). |
| Resumes | Immutable PDF content, editable names and defaults. The UUID identifies the private object. A series counter assigns never-reused version numbers within each series. Unique (user_id,series_id,version), size, SHA-256 checksum and a partial unique default per user. No file bytes. Composite FKs on (user_id,id) prevent attachments across owners. Unlink before deletion. |
| Learning | skills unique per owner and normalized name. Store proficiency, learning state and progress constrained to 0–100. Child resources reference skill. Goals have priority, deadline and ordered milestones. Roadmap items unique by (roadmap_id,position). |
| Jobs | Listings keyed by source and external ID, private imports scoped to owner. saved_jobs unique per owner/listing. Keep application snapshot when a listing expires. |
| AI | Analysis references resume version, model, method and validated output. Questions/messages unique per session and sequence. Explicit owner-scoped source links, version, model, chunk ordinal and vector. The composite primary key orders passages by owner, version, model and ordinal. Deleting either grant or source cascades to its passages. Each attempt has its own UUID. An owner and time index supports UTC day and rolling minute checks. Usage survives revocation and cascades on account deletion. |
| Messaging | One preference row per owner with an IANA zone and one switch per in-app category. Deduplicate notifications by owner and event key. Index unread by user and creation time. |
| Community | Author FKs on posts and comments. Likes unique per user/post. Reports require one content FK (profile, post or comment), reporter and moderation state. Audit records retain action, timestamp and pseudonymous target with nullable actor. |

Cascade disposable children such as tokens and chunks. Restrict cross-feature deletion until references are safely detached. Deleting an account cascades to workspace rows. The deletion trigger queues every removed PDF key in the same transaction. An idempotent local worker removes the physical file after commit and retries on later ticks. No access is possible through the API once metadata is deleted. Never cascade from a shared listing to application history. Validate deletion, pagination and cross-user isolation with real PostgreSQL fixtures per module.

## Coaching storage

V7 creates coaching_records. Each JSONB snapshot carries a kind, a title, a revision and an update time. The grant and optional document references include user_id and cascade on deletion. The history index orders by user, kind, descending time and id. Updates use an expected revision. Workspace retrieval uses a transaction-scoped temporary table with ON COMMIT DROP. Only the selected résumé has a persistent vector index.

The native migration sequence is V1–V5 and V7–V9. The vector profile includes both migration directories and permits out-of-order execution to apply optional V6 after native V9. Review pending migrations before enabling this profile. Keep it enabled once V6 is applied. Never modify Flyway history to switch modes.

## V8 · Discovery, community and administration

A job_listings row is either a shared provider record with a unique provider ID or a private import with an owner and unique per-owner URL. job_feed has one refresh reservation row. saved_jobs links an owner to a listing and optionally to an application through a composite owner key. Deleting the application clears the link. Removing an import deletes the bookmark. Tracked application snapshots remain independent.

community_content has one kind per record. A profile carries a unique alias and one profile is permitted per owner. A comment references its parent post. community_likes and content_reports enforce one like and one report per user and target. community_limit retains one admission counter per user. Removing an account cascades to owned records. Moderation audit entries retain pseudonymous target IDs and a nullable actor reference. V8 expands the allowed notification categories and adds per-user recommendations and community booleans. Fresh native databases apply V1–V5 and V7–V9. A separate upgrade test enables optional V6 afterwards.

## V9 · Reference isolation

A generated audience is either the importing member's UUID as text or the shared listing marker. The bookmark audience derives from its owner and a shared flag. V9 backfills that flag from existing listings before validating the pair of listing ID and audience. A false declaration fails the foreign key. The same pattern binds reply parents and like targets to POST records. Deletion cascades remain in effect.

The upgrade test inserts both types of bookmarks at V8, applies V9, then enables optional V6 and verifies the associations. Invalid historical associations stop migration. Investigate before retrying. Never discard rows or rewrite applied migrations as an automatic repair. Generated stored columns and constraint validation can lock or rewrite tables. Plan a backup and maintenance window for a populated deployment.
