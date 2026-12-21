# Changelog

## 0.13.0 · 2026-12-20

- Added personal demo mode with sign-in for test accounts, unavailable email workflows and cold-start guidance. The Docker health check follows the runtime port.
- Added CI verification of the static bundle, same-origin Vercel routing, guarded deployment scripts and a synthetic verification harness. See [the deployment record](REPORT.md) for provider status.

## 0.12.0 · 2026-12-20

- Added a [cloud profile](docs/CLOUD.md) for restricted Supabase PostgreSQL and private PDF storage. Added a cloud-only V10 migration for the shared read budget. Local and Compose profiles retain their migration paths.
- Added per-upload cloud consent, private storage limits, rollback and cleanup checks, cloud probes and a sandbox-only Brevo check. Kept AI generation on the offline model.
- Verified the Brevo Free sender and three sandbox requests. Added masked authentication retries, redacted status reporting and eight offline policy tests. No real mail transport is enabled.
- Raised regression completeness minimums to 65 Java tests and 65 frontend tests.

## 0.11.0 · 2026-12-20

- Added [GitHub Actions CI](docs/CI.md) with pinned actions, dependency caching, bounded jobs, required regression and image checks, and a release gate tied to the tested main commit.
- Made the regression and audit tools work across Windows and the Linux runner. Added a test-only loopback chat responder for CI. The existing offline model path remains available.
- Added workflow lint, negative release-policy cases and runtime image inspection. No hosting provider or deployment credential is configured.

## 0.10.0 · 2026-12-19

- Added non-root Compose services for Nginx, Java 21 and PostgreSQL 18 with pgvector. Three named volumes keep database state, an automatically generated key and private uploads.
- Added [local startup and verification commands](docs/DOCKER.md), including a synthetic application, PDF and vector search test across container replacement.
- Corrected the live server's response to missing CSRF tokens. Direct denials return an empty 403 without forwarding to a protected error route.

## 0.9.0 · 2026-12-19

- Migrated the Java 21 backend to Spring Boot 4.2.1, Spring Framework 7.1.1 and JUnit 6.1.3. Aligned Spring AI, Springdoc, Flyway and Testcontainers with Boot 4. React is unchanged.
- Migrated to Jackson 3 while preserving strict validation, optional milestone and coaching defaults and malformed job feed handling.

- Added a single PowerShell regression command, enforceable JaCoCo and Vitest thresholds, suite completeness checks and per-run browser reports.
- Added offline Maven and npm advisory checks and redacted history, staged and working file scans.
- Added regression checks for the administrator route, JSON validation and the dependency inventory. See [verification status](REPORT.md).

## 0.8.0 · 2026-12-19

- Enforced session continuity on browser retries and closed other open workspaces on account changes in supporting browsers.
- Added account throttles, API and browser security headers, safe error references, production profile checks and service-level administrator authorization.
- Restricted personal export fields and added Flyway V9 constraints for bookmarks, comments and likes.
- Added cross-module regression tests for signed sessions, suspensions, document integrity, consent withdrawal and schema upgrades.

## 0.7.0 · 2026-12-19

- Added anonymous Jobicy discovery, private manual imports, local filtering, explained profile matching, bookmarks and conversion to saved applications.
- Added optional public profile cards, member discussions and replies, likes, reports, account controls, moderation and an audit history.
- Added recommendation and community preferences, in-app notifications, Flyway V8 and PostgreSQL, React and Edge regression checks.

## 0.6.0 · 2026-12-18

- Added six private coaching screens, résumé and job evidence, transparent estimates, scored interviews, editable roadmaps and cited career chat.
- Added an optional, checksum-verified offline CPU model launcher. Added coverage for local inference, consent, untrusted input, revisions, account isolation and deletion.
- Added Flyway V7 and a tested upgrade path for native databases enabling the optional vector profile.

## 0.5.0 · 2026-12-18

- Added Spring AI and a local word-based embedding model, opt-in per-version résumé indexing, pgvector search and removal.
- Added private consent and usage controls, atomic per-account limits, bounded model execution, input filtering and strict response parsing.
- Added V5 for native installations and V6 for the optional vector profile. Added Testcontainers and Edge verification for vector-enabled workflows. External models remain disabled.

## 0.4.0 · 2026-12-18

- Added a responsive landing page, local feedback export, privacy, terms and light and dark themes. Live service status moved to /status.
- Sign-in now opens a protected dashboard. Added application list, board and history, interview calendar, learning and goal tracking, private résumé management, notifications and preferences.
- Added browser and component coverage for workspace routes, session expiry, mutations and downloads. The backend remains on 0.3.0 with Flyway V1–V4.

## 0.3.0 · 2026-12-18

- Added owner-scoped application, interview, skill and goal APIs with history, milestones and calendar filtering.
- Added versioned private local résumé storage, authenticated signed downloads, PDF text extraction, quotas and deletion cleanup.
- Added live dashboard queries, in-app reminders, account events, notification preferences and a broader personal export.
- Added Flyway V3 and V4, API documentation, PostgreSQL integration checks and a Playwright HTTP journey through Vite.

## 0.2.0 · 2026-12-17

- Added local identity flows, owner-scoped profile management, avatar processing, data export and account deletion.
- Added Flyway V2, live session checks, rotating refresh tokens, CSRF protection, request limits and isolated PostgreSQL and Edge regression tests.
- Verification and recovery use a private local test outbox. No external delivery is configured.

## 0.1.0 · 2026-12-17

- Established a local Java 21 and React JavaScript monorepo with a responsive status view, fail-closed API security, local OpenAPI and production configuration.
- Added the initial users migration, PostgreSQL isolation script, unit tests, coverage reports and real-browser checks.
- Recorded two-release requirements, data relationships, delivery gates and contributor guidance.
