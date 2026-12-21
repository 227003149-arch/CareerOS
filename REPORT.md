# Milestone 1 · Planning and foundation

17 December 2026 · local Git tag `milestone-1`. Use `git show --stat milestone-1` for the exact commit and file inventory.

## Delivered

- Baseline requirements, acceptance matrix, architecture, ER diagram, learning guide, security boundaries, contributor policy and roadmap.
- backend/pom.xml and src with Spring Boot 3.5.16, security policy, actuator, local Swagger, production profile, initial users migration and MockMvc tests.
- frontend package manifest and lock, Vite, Tailwind, routing, live health page, original SVG, lint, Vitest and Playwright. scripts/smoke.ps1 and check.sql automate local integration. Git ignores local configuration, logs, dependencies and build outputs.
- Chose native isolated PostgreSQL 18.6 on a separate loopback port. The existing Windows database was not the migration target. Only users is implemented. Future schema changes follow their modules.

## Verification

| Command or check | Observed result |
| --- | --- |
| git init -b main, git diff --cached --check | Local repository, no whitespace errors. Targeted staged credential and personal path scan found no matches. |
| mvn -B -ntp clean verify in backend | Executable JAR built. Two security tests passed with zero skips. JaCoCo covered 11/14 lines overall and 10/11 security configuration lines. The separate browser run is outside JaCoCo. |
| npm ci, npm ls --all, npm run lint | Clean install, valid dependency tree and lint passed. |
| npm test | Two Vitest tests passed. Status and health modules covered 13/13 lines and 5/6 branches. |
| npm run build, npm audit | Vite production build passed. npm reported zero known vulnerabilities for this lockfile. No comprehensive backend vulnerability audit yet. |
| scripts/smoke.ps1 | Flyway V1 applied. SQL verified migration history, default role/status and email uniqueness. Health disclosed aggregate status only, OpenAPI returned a document and anonymous actuator environment access returned 401. |
| npm run e2e via smoke script | Four Edge tests passed on final run. Live health, network failure, retry and fallback navigation checked. No horizontal overflow at 375, 768 or 1440 px. Reviewed mobile and desktop screenshots. Temporary servers stopped. |

## Corrections and boundaries

Removed unused Jest DOM due to its Vitest peer mismatch and moved off deprecated ESLint 9 to 10. Split the SQL fixture out of a PowerShell quoting failure. Flyway 11.7.2 warned about PostgreSQL 18, so pinned 11.20.3 and repeated verification without the warning.

No business logic is present to measure against the 80% business coverage target yet. This is a development foundation. No persistent database provisioned, accounts connected, paid services activated, deployment or license applied. Packages came from public Maven Central and npm. The next milestone is authentication and user management, with real email delivery gated on authorization.

# Milestone 2 · Local authentication and user management

17 December 2026 · Git tag `milestone-2`. See `git diff --stat milestone-1 milestone-2` for the file inventory.

## Changes

Spring Security resource server, auth and user packages, common problem responses, two profiles and Flyway V2. New React routes, account service, security panel, photo cropping and data export. Updated Vite proxy, smoke script, test suites, architecture, security, roadmap, acceptance criteria, learning guide and local identity walkthrough.

The implementation uses parameterized JDBC transactions for PostgreSQL locking and token consumption. The local outbox permits testing without any provider. Production delivery fails closed. See SECURITY.md for operational limits.

## Verification

| Check | Observed |
| --- | --- |
| mvn -f backend/pom.xml -B -ntp clean verify | 4 tests passed with zero skips. Executable 0.2.0 JAR built. |
| scripts/smoke.ps1 with PostgreSQL 18 and IdentityIT | 5 integration tests passed with zero skips. Flyway V1/V2, SQL constraints, CSRF, role restrictions, replay, expiry, recovery, revocation, owner isolation, avatar validation, export, email and password changes, deletion and health checks passed. |
| JaCoCo after the integration run | 288/299 backend lines, 69/70 IdentityService and 26/27 ProfileService. |
| npm run lint, npm test, npm run build | Lint passed. 12 tests passed. 108/129 lines covered across pages, components and services. Vite production build succeeded. |
| npm run e2e through smoke script | 5 Edge tests passed, including the mobile and desktop account journey plus existing status tests. Inspected mobile sign-in and desktop profile screenshots. Test servers stopped. |

Initial redirected pg_ctl output stalled the first run. Stopped the isolated instance and reran directly. The recovery test initially filled a field during navigation. Waiting for the mounted form and asserting its value fixed the race. Removed an unused test import and repeated lint and builds. A version edit briefly affected two transitive lock entries. Restored both and verified the lockfile diff.

External email, cloud accounts, public deployment, a full security audit and production signing-key management remain outside this local milestone. No paid services or external account access. Next is M3, core backend modules.

# Milestone 3 · Local core backend

18 December 2026 · backend 0.3.0 · local tag `milestone-3`. Use `git diff --stat milestone-2 milestone-3` for the file inventory. The React package remains at 0.2.0 until its next feature release.

## Delivered

- Application CRUD, filters, board counts, history and stage transitions. Interview CRUD, calendar ranges, upcoming appointments and reminders.
- Skills, learning links, role requirements, goals, milestones and progress. Dashboard aggregates and in-app preferences, account events, deduplication and read state.
- Versioned private PDF uploads, default selection, naming, association, signed download, text extraction and deletion queue. Extended account export and deletion across owner-scoped tables.
- Added modules in backend/src/main/java/com/careeros, V3–V4 under db/migration, backend unit and integration coverage, scripts/check.sql and smoke.ps1 checks, and frontend/tests/core-api.spec.js. Updated the environment template, [API guide](docs/CORE_API.md), architecture, schema, learning, security and delivery documents.

Spring Data JPA handles application lists and updates. Spring JDBC handles explicit locks, projections and batch reads. Development uses private local files with a 2 MiB file cap, 10 MiB default owner quota and 120-second owner-bound signed links. File deletion becomes inaccessible at database commit and uses a retry queue for physical cleanup. New dependency Apache PDFBox 3.0.8 was retrieved from public Maven Central. No cloud provider or account is connected.

## Verification

| Command or check | Observed on the final run |
| --- | --- |
| mvn.cmd -f backend/pom.xml -B -ntp clean verify | Passed. Five backend unit and security tests, zero skips. Executable backend/target/careeros-0.3.0.jar. |
| scripts/smoke.ps1 -IntegrationOnly during development, then scripts/smoke.ps1 | Final PostgreSQL integration run passed all 11 tests, including six CoreIT cases and five IdentityIT cases. No skips. Used a disposable loopback cluster, synthetic identities and generated PDFs. |
| Flyway and scripts/check.sql | V1 through V4 applied and validated. SQL checks verified account defaults, duplicate rejection and a cross-owner foreign key violation. Hibernate validated the mapped application table. |
| Local API checks | Aggregate health, hidden actuator configuration, bearer scheme and seven resource contracts passed. Confirmed distinct OpenAPI input and paginated response types. |
| npm.cmd ci --prefer-offline --no-fund --no-audit, npm.cmd run lint, npm.cmd test, npm.cmd run build | Lockfile install, lint, all 12 Vitest tests and production build passed. 108/129 frontend lines covered (83.72%). |
| npm.cmd run e2e via the smoke script | Six Playwright tests passed. Five browser cases plus a real HTTP journey through Vite, the packaged server and PostgreSQL. Verified multipart upload above 220 KB, byte-for-byte download, extraction, applications, interviews, learning, goal completion, metrics, reminders and revocation after account deletion. Reviewed mobile sign-in and desktop profile screenshots. Test services stopped. |
| JaCoCo after integration | 850/874 backend lines (97.25%). Seven core feature packages covered 512/523 (97.90%). Their service classes covered 185/186 (99.46%). |

## Findings and fixes

An inaccessible enum broke Spring Data group projections. Made the application stage type public. A MockMvc helper read the Content-Length header as a body size and missed JSON without that header. Switched to the actual bytes. An incremental build started before the résumé service file existed and passed after the module was complete. Swagger reused a generic schema across four unrelated request types. Renamed request and response records and added a live schema regression check. Kept the 220 KB write limit on regular requests and allowed bounded multipart data only at the upload endpoint.

## Remaining scope

M4 builds the core web screens, visual board, calendar, charts and confirmations. The current dashboard and inbox refresh in-app reminders on demand. There is no background email guarantee. External storage, real email, job recommendations and AI stay on later milestones. Local files use OS permissions, with no malware scanner, parsing sandbox or encryption at rest. Public deployment and a full security or dependency audit remain pending. No external account access, paid activation or production database migration occurred.

# Milestone 4 · Core frontend

18 December 2026 · Local tag `milestone-4`. Use `git show --stat milestone-4` for the commit and complete inventory.

## Delivered

- React JavaScript SPA 0.4.0 connects to the existing Spring Boot 0.3.0 API. No schema changes, new packages, providers or paid resources. The landing page links to registration, sign-in, local feedback download, privacy, terms and live status. Sign-in opens the dashboard.
- frontend/src/main.jsx, layouts/Shell.jsx, context/Workspace.jsx, components/UI.jsx and Editor.jsx, utils/workspace.js, styles/workspace.css and public/summit.svg provide navigation, protected routes, theme, feedback, forms and responsive layouts. Updated account, security, status and profile behavior and the Axios client.
- New Public, Dashboard, Applications, Trackers, Resumes and Inbox pages include settings, list and board stage changes, history, scheduled and upcoming interviews, monthly calendar, skill filters, goals and milestones, PDF versions, extracted text, authenticated downloads and notification preferences. The board uses a stage selector and horizontally scrolling lanes. Feedback saves locally. The chart loads separately with its route.
- Extended coverage collection in vite.config.js. Added tests/workspace.test.jsx, tests/workspace.spec.js and tests/pdf.js. Updated account, API and status tests and maintained the project guides, delivery checklist, acceptance criteria and security notes.

## Verification

| Command or check | Observed |
| --- | --- |
| npm.cmd ci --offline --no-fund --no-audit | Installed the locked dependency tree from the local cache. |
| npm.cmd run lint, npm.cmd test, npm.cmd run build | Passed. 38 tests in 4 files. 432/475 lines (90.94%), 380/464 branches (81.89%), 216/237 functions (91.13%). Production build emitted a separate dashboard chunk. |
| mvn.cmd -B -ntp -f backend/pom.xml clean verify | Passed all 5 Java unit and security tests. Packaged the existing 0.3.0 backend. |
| scripts/smoke.ps1 | Isolated local PostgreSQL. 6 CoreIT and 5 IdentityIT cases passed without skips. Flyway applied and validated V1–V4. SQL constraints, owner isolation, aggregate health, actuator denial and protected OpenAPI schemas passed. JaCoCo covered 850/874 backend lines (97.25%). |
| npm.cmd run e2e through scripts/smoke.ps1 | All 8 Playwright tests passed on the final run in 34.5 seconds, including live API requests through Vite and a full synthetic registration-to-sign-out journey in Edge. Verified application search, board moves, résumé upload and download, interview scheduling, calendar, skill updates, goal persistence, reminder preferences, dashboard data and mobile deletion with cancel and accept. |
| Rendered layouts | Reviewed landing at 375, 768 and 1440 px and the board and dashboard at 375 and 1360 px. Screenshots are generated under frontend/test-results. The final mobile marker aligned with its tick. The smoke script stopped its test servers. |
| git diff --cached --check and staged review | No whitespace errors, generated artifacts, personal paths or credential matches in the staged changes. |

## Findings and fixes

The first browser run failed three checks. A late identity response could overwrite a profile photo edit. Initialized the form from the protected session and prevented redundant identity loads. Scoped the terms link to the footer and located the résumé selector by accessible role. The milestone checkbox changes after server confirmation. The test now checks it again after reload. A passing run still revealed duplicate React keys on the board and a transient chart marker offset on resize. Separated the keys, disabled chart animation and added regression assertions. Also removed the redundant tablet menu and widened the mobile search field.

## Remaining scope

Local development only. Browser checks used Microsoft Edge. Full cross-browser and assistive-technology review remains open. Use synthetic data, including files. No hosted storage, email provider, background reminder guarantee, external feedback delivery, AI, public hosting or remote Git operations. M5 covers AI infrastructure, consent, quotas and failure handling. External accounts, services and credentials still require approval.

# Milestone 5 · Local AI infrastructure

18 December 2026 · Local tag `milestone-5`. Use `git show --stat milestone-5` for the exact changes.

## Delivered

- Added Spring AI 1.1.8 and Testcontainers 1.21.4 to backend/pom.xml. Both application packages are at 0.5.0. The backend ai package implements owner-scoped consent, metering, structured response validation, bounded model calls, local embeddings and per-version retrieval. ResumeText reuses the résumé module’s ownership and file checksum checks. Updated SecurityConfig and WorkspaceExport.
- Added Flyway V5 for grants and attempt metadata. The optional vector profile includes V6 for pgvector and private indexed excerpts. Existing applied migrations remain unchanged. A revocation cascades to indexed passages, preserves usage and prevents stale grants from authorizing new work.
- Added frontend/src/components/LocalAI.jsx, Settings and Résumés controls, privacy information and specific quota and request error handling. Updated component and Edge tests, CoreIT, AiGatewayTests, PgvectorCheck, scripts/check.sql and scripts/smoke.ps1. Added scripts/verify-vector.ps1 and [the local AI guide](docs/AI.md). Updated the roadmap, security, requirements, architecture, schema, acceptance criteria, learning guide, changelog and README.
- The default local embedding model hashes word counts into a 512-dimensional vector. It needs no model weights, remote API, subscription or payment. A fixed-prompt Spring AI chat adapter is exercised only with controlled responses. See the [public provider terms review](docs/AI.md#external-provider-review) for the reason real documents stay local.

## Verification

| Command | Final result |
| --- | --- |
| npm.cmd ci --offline --no-fund --no-audit, npm.cmd run lint, npm.cmd test, npm.cmd run build | Passed. 41 Vitest tests. 459/502 lines (91.43%), 423/513 branches (82.45%). LocalAI.jsx reached 100% lines. |
| mvn.cmd -B -ntp -f backend/pom.xml clean verify | Passed 14 tests, including 9 AI gateway checks. No skips. Packaged careeros-0.5.0.jar. |
| scripts/smoke.ps1 | Native PostgreSQL 18 validated and applied V1–V5. All 12 integration tests passed with no skips. SQL checks, hidden actuator configuration, aggregate health and OpenAPI protection including /ai/settings passed. All 8 Playwright tests passed in 31.8 seconds. Test servers stopped. |
| scripts/verify-vector.ps1 | All 5 PgvectorCheck tests passed on PostgreSQL 18 with pgvector 0.8.2 and Flyway V1–V6. Includes one additional Edge journey counted once in this suite. Confirmed real PDF extraction, indexing, query, isolation, deletion, consent rotation and budget enforcement. Concurrent test admitted exactly 12 of 18 calls with a test-only limit of 12. Runtime default is 5 per minute. |
| JaCoCo after both database runs | 1072/1101 Java lines (97.37%). AI package 217/224 lines (96.88%). |
| Browser and staged review | Inspected 1360 px desktop and 375 px mobile Settings plus mobile passage search in Edge. Reviewed staged changes and git diff --cached --check. A pattern matched the diff prefix beside a Java annotation. The source-only scan found no sensitive additions. |

## Findings and fixes

The first retrieval assertion assumed all adjacent lines were in separate passages. A correct match included neighboring text at a chunk boundary. Added a first-passage marker and checked the sole returned ordinal, matching content, positive similarity, redaction and absence of that marker. The first combined Edge and MockMvc run failed at registration. Replaced the test CSRF helper with a real cookie and masked header in PgvectorCheck and asserted the registration status. The browser journey then passed. The UI now distinguishes daily allowance errors from the shorter rate limit.

## Remaining scope

Native PostgreSQL on this workstation has no pgvector extension. The container verification used a separate database. No system extension, external account, real provider, cloud resource, remote Git operation, paid service or deployment was needed. Public artifacts came from Maven Central and anonymous Docker pulls. Local retrieval measures word overlap. Redaction is heuristic. Model token counts are conservative local reservations. No live generation, semantic model quality or provider-specific quota was verified. M6 covers the AI product workflows. Any external model use needs separate authorization and a suitable data-handling review.

# Milestone 6 · Local AI features

18 December 2026 · CareerOS 0.6.0 · local checkpoint milestone-6

Implemented [the six coaching workflows](docs/COACH.md) in the existing Java 21 modular monolith and React SPA. V7 stores consent-bound private records with revision checks. The profile-aware model boundary, quota controls, exports and settings now cover coaching. The local evidence view remains usable without generation. No account connection, paid service, external inference, system installation, remote Git action or deployment was used.

## Verification

| Command or check | Result |
| --- | --- |
| `mvn.cmd -B -ntp -f backend/pom.xml clean verify` | Built the Java 21 jar. All 19 tests passed, including all practice tracks and difficulties, unsupported chat claims, injection handling, failure mapping, scoring and plan limits. |
| `npm.cmd ci --offline --dry-run --no-fund --no-audit` and `npm.cmd ls --offline --depth=0` in frontend | Lockfile check reported up to date. The existing dependency tree was reused. Package changes only bump the project version. |
| `npm.cmd run lint`, `npm.cmd test`, `npm.cmd run build` in frontend | Lint and production build passed. All 49 tests passed. Vitest reported 91.75% lines and 83.90% branches. |
| `./scripts/smoke.ps1` | All 15 integration tests and 8 Edge journeys passed on isolated native PostgreSQL. Flyway applied V1–V5 and V7. SQL, authorization, health and OpenAPI checks passed. Verified owner filtering, source deletion, consent, revisions, export and history. |
| `./scripts/local-model.ps1 -Verify` | All 7 PgvectorCheck tests passed on PostgreSQL 18 with pgvector 0.8.2. Includes a live Edge journey through all six workflows using Qwen2.5-1.5B-Instruct and CPU llama.cpp, plus account isolation, evidence refresh, quotas, rollover, migrations and revocation. The final run had 98 passing checks across suites, counting this nested journey once. |
| Coverage | Combined JaCoCo line coverage was 1,395/1,433 (97.35%) overall and 539/555 (97.12%) in com.careeros.ai. |
| Manual review and cleanup | Inspected 1360 px desktop review, interview and assistant screens and a 375 px mobile roadmap in Edge. The final assistant showed the verified source fallback on sparse input. Confirmed the native cluster stopped and no test pgvector container or llama-server remained running. Reviewed staged files, git diff --cached --check, an added-line credential and local-path scan and git check-ignore for the model and executable. |

## Findings and fixes

- Resumed an interrupted anonymous weight download and verified the complete SHA-256 against the pinned publisher metadata. Checked the llama.cpp archive and pinned the server executable. The model and runtime are ignored workspace files. The [guide](docs/COACH.md) includes sources, checksums and startup steps.
- A frontend history test matched both the open and delete controls. Scoped it to the intended accessible button name and reran the suite.
- The first live assistant response added unsupported details to a short synthetic résumé. Restricted generated responses to verified source spans, provided an explicit fallback and added unit and browser regression checks. Reviewed the updated reply. Job comparisons now retain a redacted job excerpt alongside the résumé evidence.
- Native V7 can precede optional V6. Enabled out-of-order migration only in the vector profile, which produces an expected Flyway warning. Verified both the initial fresh vector sequence and a separate native-to-vector upgrade. Existing migrations were left intact.

## Limits and next steps

Use synthetic fixtures. The local model can give inaccurate advice. Scores and duration estimates are heuristics. The interview bank covers three questions per track, with a generated opening scenario and feedback. Retrieval uses word overlap, bounded recent records and an explicitly indexed résumé. Saved turns can retain earlier excerpts. Revocation removes coaching history and indexes. The workstation’s native PostgreSQL lacks pgvector. The verified vector run used a separate temporary database. Interactive chat needs a dedicated vector-capable database. No production environment was tested.

M7 covers job discovery, matching, community, notifications and moderation. Any external provider, account or publication needs separate approval.

# Milestone 7 · Jobs, community and administration

19 December 2026 · CareerOS 0.7.0 · local checkpoint milestone-7

[Feature and API guide](docs/DISCOVERY.md) · [Security notes](SECURITY.md)

Implemented the approved anonymous Jobicy public feed and private manual imports, local search and matching, saved jobs, application conversion, optional offline AI explanations and in-app recommendations. Added opt-in public aliases and bios, posts, comments, likes, search, reporting, moderation, account state transitions, aggregate operational statistics and an audit log. Flyway V8 is additive to the existing profiles and expands notification categories. No real administrator was provisioned. No external account, commercial endpoint, credentialed provider, paid service, system change, email delivery, remote Git action or deployment was used.

## Checks

| Command or check | Result |
| --- | --- |
| `mvn.cmd -B -ntp -f backend/pom.xml "-Dtest=JobicyCheck" test` | One explicit anonymous public request parsed 50 Jobicy listings with source links. No job results were committed. All repeated regression runs use a mocked provider. |
| `mvn.cmd -f backend/pom.xml test-compile`, `./scripts/smoke.ps1 -IntegrationOnly` | Compilation and all 20 native PostgreSQL integration tests passed. Includes anonymous projection, import isolation, attribution source validation in the parser suite, bookmarks, tracking, consent, duplicate reports, account throttling, role checks, hiding, session removal and notification reconciliation. |
| `mvn.cmd -B -ntp -f backend/pom.xml clean verify` | All 22 unit and security tests passed including malformed, expired and off-domain feed records, provider retry delays, skill boundaries and group weights. |
| `npm.cmd ci --offline --dry-run --no-fund --no-audit`, `npm.cmd ls --offline --depth=0` | Lockfile and installed tree checked offline. Reused existing dependencies. |
| `npm.cmd run lint`, `npm.cmd test`, `npm.cmd run build` in frontend | Lint, all 59 tests and production build passed. Vitest reported 92.55% lines and 83.54% branches. |
| `./scripts/smoke.ps1` | All 20 PostgreSQL integration tests and 9 real Edge journeys passed on the final native run. V1–V5, V7 and V8, SQL, health, authorization and OpenAPI checks passed. Used two local roles for posting, reporting, hiding content and reviewing the audit. A separate `npm.cmd run e2e -- reviewer.spec.js --output=../backend/target/reviewer-browser` passed after a style adjustment to keep review actions readable at 375, 768 and 1360 pixels. Lint and the production build passed again. |
| `./scripts/local-model.ps1 -Verify` | Seven tests passed with PostgreSQL 18 and pgvector 0.8.2, including enabling V6 after V8, prior AI workflows and a real local job explanation in Edge. Counted the nested browser journey once. The complete regression comprised 118 checks plus the separate live public Jobicy check. |
| Combined JaCoCo lines | 97.01% overall (1,717/1,770), jobs 92.22%, community 100%, administration 98.15%, notifications 100% and AI 97.14%. |
| Inspection | Inspected desktop and mobile jobs, discussion and admin screens. Checked the staged file list and diff, whitespace, added lines for credentials or personal paths, and ignored runtime and test files. Confirmed native test shutdown, zero remaining test pgvector containers and zero llama-server processes. |

## Findings and adjustments

The initial 49-test frontend suite covered 75.85% of the expanded lines. Added ten workflow tests covering failures, ownership boundaries in the UI, public profile consent, filters, explanations, reporting and administrator actions. The first mobile inspection showed the results below the entire filter form. Added a collapsible mobile filter and feed panel. Kept discussions expanded after a reply. Updated the reviewer screenshot check to wait for both reports and live statistics. Added dashboard matches alongside inbox alerts.

## Limitations and next steps

Jobicy covers a recent remote-only batch. Direct commercial application links are excluded. A user can paste an official link privately. Availability can change between refreshes. The deterministic score measures wording overlap, offers no hiring guarantee and never submits an application. Explanations require local consent and the offline model. Community profiles are optional and moderation requires a reviewer. Alert refresh is on demand. External email remains unconfigured. Tests use synthetic records and disposable local databases. M8 is the security and cross-module isolation review.

# Milestone 8 · Security review and cross-module isolation

19 December 2026 · CareerOS 0.8.0 · local checkpoint milestone-8

[Review matrix and remaining risks](docs/ISOLATION.md) · [Security notes](SECURITY.md) · [Schema changes](docs/DATABASE.md)

## Findings and changes

- A renewed token previously needed only the same subject for a browser retry. The client now checks the session ID as well, rejects stale responses and signals other open tabs on account changes. Access tokens stay in memory. Added path checks and restricted the options passed to the authenticated client.
- Source throttles alone did not group repeated attempts against one account. Added bounded account counters for login, password confirmation and code requests. Added production profile checks and method authorization for administrator operations.
- The export selected entire rows from most tables and removed some fields afterwards. It now selects explicit fields across 19 tables. Unexpected API errors return a reference and omit private exception details from the handler log and response.
- Application queries filtered private imports, but database references did not enforce every relationship. V9 binds saved jobs to the correct audience and restricts replies and likes to posts. Checked both fresh migration and upgrade of existing bookmarks.
- Added API and browser security policies. Confirmed that changes to stored document bytes block download, extraction and analysis before model usage. Verified that reinstating an account or restoring consent cannot bring back its earlier session or deleted chat.

## Verification

| Command or check | Final result |
| --- | --- |
| `mvn.cmd -B -ntp -f backend/pom.xml clean verify` | 27 unit and security tests passed. Java 21 packaging passed. |
| `./scripts/smoke.ps1 -IntegrationOnly` and `./scripts/smoke.ps1` | All 24 PostgreSQL integration tests passed on the rerun and the clean run. All 10 native Edge journeys passed. SQL checks, health, OpenAPI and authorization checks passed. The SQL test transaction rolls back its synthetic rows. |
| `npm.cmd ci --offline --dry-run --no-fund --no-audit` and `npm.cmd ls --offline --depth=0` in frontend | Existing dependencies and lockfile matched. No dependency change. |
| `npm.cmd run lint`, `npm.cmd test` and `npm.cmd run build` in frontend | Lint, 64 tests and production build passed. Vitest measured 92.61% lines and 83.57% branches. |
| `npm.cmd run e2e -- reviewer.spec.js --output=../backend/target/reviewer-browser` and local Vite preview via `node --input-type=module` | The separate reviewer test passed. Inspected desktop and mobile administrator views, the mobile dashboard, local search and desktop coach. The built sign-in page loaded in Edge at 375 and 1360 px with expected headers, restricted script and connection policies, no runtime or CSP errors and no horizontal overflow. |
| `./scripts/local-model.ps1 -Verify` | All eight PgvectorCheck tests passed, including the nested Edge journey with offline generation, grant isolation and the V8 → V9 → optional V6 migration on PostgreSQL 18 with pgvector 0.8.2. |
| Coverage | Combined JaCoCo lines reached 97.03% (1,763/1,817). Security 100%, authentication 97.20%, user 98.33%, résumé 94.25%, administration 98.15% and AI 97.14%. |
| Local review | Checked the staged names, diff, `git diff --cached --check`, added lines for credential patterns and personal paths, ignored runtime artifacts and relative documentation links. Verified zero remaining test pgvector containers, model processes and listeners on native and preview test ports. |

The final suite counted 133 tests once each. The repeated reviewer check and the browser journey nested in PgvectorCheck are not counted again. The first integration run exposed a missing goal progress value in a test fixture and a local code replacement failure on Windows. Corrected the fixture and used a direct no-follow write in the private test outbox. Repeated code delivery passed on subsequent runs.

## Limits and next steps

This review used synthetic records, temporary databases, a simulated job feed and the approved offline model. No external accounts, paid services, real email, live job refresh, remote Git operation, system installation or deployment were used. Cost was ₹0. Single-process counters reset on restart. Deployment needs TLS and host policies, protected storage, isolated PDF processing and operational controls. A local staged diff scan is limited in scope. M9 covers full regression, coverage gates, dependency advisories and broader secret checks.

# Milestone 9 · Regression, coverage and security checks

19 December 2026 · 0.9.0 initial checkpoint · **Three Spring advisories blocked this run. [Resolved in the final verification](#milestone-9--framework-upgrade-and-final-verification).**

[Run the checks](docs/REGRESSION.md) · [Review the remaining Spring findings](docs/REGRESSION.md#spring-release-blocker)

Added a repeatable PowerShell runner, JaCoCo and Vitest thresholds, report completeness checks, offline advisory comparison, and history, index and working file scans. Added verification of JSON validation errors and controller response types. The Edge candidate journey now checks direct access to /admin, prevents admin API reads by the member UI and returns to the dashboard with the keyboard.

## Commands and observed results

| Command or check | Result |
| --- | --- |
| `pwsh -NoProfile -File scripts/prepare-checks.ps1` | Downloaded pinned Gitleaks 8.30.1 and OSV-Scanner 2.8.0 releases with SHA-256 verification into the ignored project cache. Public databases were dated 18 December 23:48 UTC for Maven and 19 December 01:18 UTC for npm. |
| `mvn.cmd -B -ntp -f backend/pom.xml clean verify` | Resolved compatible patches from public Maven Central and packaged the Java 21 backend. All 27 unit and security tests passed. |
| `pwsh -NoProfile -File scripts/regression.ps1` | The local runner passed application and coverage stages, then stopped at the dependency gate. An overall nonzero exit is intentional while the three advisories remain. |
| `npm.cmd ci --offline --no-audit --no-fund`, `npm.cmd ls --all --offline`, lint, Vitest and production build | Installed 301 locked packages from cache. All 64 tests passed. Coverage including the entry point reached 90.93% lines, 83.02% branches, 90.02% functions and 89.21% statements. |
| `scripts/smoke.ps1` | 25 PostgreSQL tests and 10 native Edge journeys passed. Verified Flyway V1–V5 and V7–V9, transactional SQL assertions, OpenAPI, health and authorization. No schema change. Inspected the 375 px status screen and 1360 px reviewer screen. |
| `scripts/local-model.ps1 -Verify` | All 8 PgvectorCheck tests passed, including the real local model Edge journey and the populated V8 → V9 → optional V6 migration. |
| `scripts/check-coverage.ps1` | 134 checks passed with the nested Edge run counted once. JaCoCo XML showed 97.02% lines (1,761/1,815) and 82.07% branches (673/820). Every feature package exceeded 80% lines. Vitest truncates the displayed function percentage for 352/391, which rounds to 90.03%. |
| Negative controls | `mvn.cmd -o -f backend/pom.xml jacoco:check@regression` rejected unit-only coverage. The completeness gate rejected missing PgvectorCheck. A separate Vitest security-only run with a temporary coverage directory failed all four coverage thresholds as expected. Gitleaks detected a randomly generated synthetic marker with its configured finding exit code. |
| `scripts/check-secrets.ps1` and staged review | Gitleaks checked all eight prior local commits, staged changes and working sources with no matches. Staged file and sensitive pattern checks passed. Verified local documentation links and ignored runtime and test artifacts. |
| `scripts/check-dependencies.ps1` | The scan found 26 advisory matches in nine Java artifacts before patching. The final scan checked all 157 Maven and 341 distinct npm package versions. Three Java matches remained and zero npm matches were reported. The lockfile includes six bundled packages whose integrity is provided by the parent archive. Checked identities and versions against the returned inventories. |

## Remediation and decision

Pinned Commons Compress 1.28.0, Commons Lang 3.18.0, Jackson BOM 2.21.10, Log4j 2.25.6, PostgreSQL JDBC 42.7.15 and embedded Tomcat 10.1.63. This cleared 23 advisory matches. The unresolved Spring Web and Web MVC findings are GHSA-549f-4rpc-3rw9, GHSA-j9f9-w8pj-32f8 and GHSA-pc63-qcmh-9cmg. OSV labels two critical. The reviewed API does not use the affected view features. No findings were hidden or waived.

Spring's 6.2 fixes require enterprise support. The free migration to Spring Framework 7 with Spring Boot 4 requires JUnit 6 for Spring tests, conflicting with the specified JUnit 5 stack. Approval was pending at this checkpoint. The subsequent approved migration and final regression are recorded below. No milestone tag or release was created at this point.

All work used synthetic fixtures, anonymous public downloads and local services. The job provider was mocked. Confirmed zero remaining test containers, test listeners and model processes. No external account access, cloud provisioning, deployment, system installation, remote Git operations or paid services. Cost ₹0.

# Milestone 9 · Framework upgrade and final verification

19 December 2026 · CareerOS 0.9.0 · local tag milestone-9

This entry supersedes the blocked development checkpoint above. The owner approved the free upgrade to Spring Boot 4, Spring Framework 7 and JUnit 6. Java 21 and the React JavaScript SPA remain in place. The three outstanding Spring 6.2 findings were resolved through the upgrade. No scanner rules or thresholds were lowered.

## Upgrade and fixes

- Spring Boot 4.2.1 manages Spring Framework 7.1.1, Spring Security 7.2.1, JUnit Jupiter 6.1.3, Jackson 3.1.9, Flyway 12.11.0, embedded Tomcat 11.0.30 and Testcontainers 2.0.5. Spring AI 2.1.1 and Springdoc 3.3.0 complete the backend update. Removed superseded version overrides. Maven resolves the approved project dependencies from public Maven Central.
- The first test compile exposed changed multipart request builder types. The test helpers now use the common Spring 7 base class. Updated MVC test annotations and the PostgreSQL Testcontainers package.
- The first database run exposed new Jackson handling of missing primitive values. Two tests returned 400 on legitimate requests. Added explicit defaults for omitted milestone completion and initial coaching revision fields. Kept strict unknown-field and numeric enum validation. Expanded tests for numeric status and malformed feed input.
- A subsequent smoke run rejected extra public health metadata. Disabled the new default probe groups and explicitly hid component details. The original status-only assertion remains in force.
- The packaged JAR inspection identified the Spring Boot loader and tools introduced during repackaging. The offline inventory now includes both and checks every packaged library against the resolved classpath or the expected Boot tools.
- A separate Java 21 check used the cached Spring Security 6.5.11 and 7.2.1 encoders in isolated class loaders. The new encoder accepted the correct synthetic password for an old-format hash and rejected another input. No stored user credentials were used.

## Final checks

| Command or evidence | Result |
| --- | --- |
| `mvn.cmd -B -ntp -f backend/pom.xml clean verify` and `scripts/smoke.ps1 -IntegrationOnly` during migration | Iterated on the failures above before the final clean regression. |
| `scripts/prepare-checks.ps1` | Refreshed anonymous public snapshots. Maven dated 18 December 23:48 UTC and npm dated 19 December 10:34 UTC. |
| `pwsh -NoProfile -File scripts/regression.ps1` | Exit 0. All local gates passed. Counted 134 checks, including 60 Java tests, 64 frontend tests and 10 native browser journeys. The one additional vector journey is already inside the Java total. No skipped or flaky tests. |
| Java 21, native PostgreSQL 18 and Edge | Packaged backend, 27 unit and security tests, 25 native integration tests, native Flyway history through V9, transactional SQL checks, status-only health, OpenAPI, access control and 10 browser journeys passed. |
| `npm.cmd ci --offline --no-audit --no-fund`, dependency tree, lint, Vitest and build | 64 tests passed. Frontend coverage reached 90.93% lines, 83.02% branches, 89.21% statements and 90.02% functions in Vitest. |
| `scripts/local-model.ps1 -Verify` | All 8 PgvectorCheck tests passed with PostgreSQL 18, pgvector 0.8.2 and the approved CPU model, including a populated V8 → V9 → optional V6 migration and the full vector Edge journey. |
| `scripts/check-coverage.ps1` | JaCoCo reported 97.03% lines (1,762/1,816) and 82.16% branches (677/824). All 15 feature packages reached at least 90.48% lines. The 80% thresholds remain unchanged. |
| `scripts/check-dependencies.ps1` | Verified 120 packaged libraries and the launcher. No matches across 181 distinct Maven and 341 npm package versions. A preliminary scan requested before Surefire finished failed closed on the missing report. Rechecking after completion passed. |
| `scripts/check-secrets.ps1`, `git diff --cached --check` and manual review | Gitleaks found no matches in the local history, staged additions or working sources. Whitespace, local documentation links, ignored outputs and sensitive addition checks passed. |
| UI inspection and cleanup | Inspected the mobile status and local résumé search screens and desktop reviewer view. Confirmed no remaining test containers, listeners or model processes. |

## Boundaries and next steps

The regression used synthetic data, controlled job responses and the approved offline model. Scans cover known advisories in the snapshots and the local default Gitleaks rules. They cannot certify the absence of vulnerabilities or sensitive information. Build plugins, host software, container layers and inference binaries are outside the Maven and npm audit. See [the regression guide](docs/REGRESSION.md) and [security notes](SECURITY.md). No external accounts, system installations, paid services, email delivery, deployment, remote Git operations or real job refresh were used. Cost ₹0.

Milestone 10 covers non-root images, Docker Compose and local storage verification.

# Milestone 10 · Local Docker Compose

19 December 2026 · CareerOS 0.10.0 · local tag milestone-10

## Delivery

- Built digest-pinned multi-stage Java 21 and React images plus PostgreSQL 18 with pgvector. The three non-root services drop all capabilities, use read-only root filesystems and allow writes only to their required mounts and temporary locations.
- Added an [anonymous Windows launcher and storage guide](docs/DOCKER.md). Two networks separate web and database traffic. PostgreSQL creates the extension, a restricted role and an application password on first initialization. Spring reads the password through a read-only config tree. Flyway migrations were unchanged.
- Added an isolated container replacement test. Updated the native smoke check to follow the project version and exercise the live CSRF denial.

## Docker verification

| Command or check | Observed result |
| --- | --- |
| `docker compose config --quiet`, rendered config and `scripts/compose.ps1 status` | Default bindings are 127.0.0.1 on 5173 for web and 5433 for PostgreSQL. The API has no host port. The separate test project used 15174 and 15433. |
| `docker compose build` and `docker compose up -d --no-build --wait --wait-timeout 240` | All three services built and became healthy in dependency order. The Maven image build passed 27 tests. The Node 24 build installed the locked dependencies and built the SPA. The initial empty database applied nine migrations. |
| `docker compose exec`, image inspection and Windows `pg_isready` | Nginx 1.30.9 ran as UID 101, Temurin 21.0.13.1 as 10001, PostgreSQL 18.4 with pgvector 0.8.2 as 999. Host port 15433 accepted connections. Checked runtime metadata for password, API key and token variables without printing any values. |
| `pwsh -NoProfile -File scripts/compose.ps1 verify -TestProject careeros-m10-6142f8ccad` | Passed on the isolated test project. Verified health, non-root identities, read-only roots, dropped capabilities, restricted login, disabled postgres password, nine applied migrations, private route restrictions and CSRF. All three container IDs changed. Refresh rotation worked. Old bearer and PDF links failed. A saved application, exact PDF bytes and search result survived without reindexing. |
| Edge on the Compose origin | Signed in through Nginx, loaded /resumes directly and found the saved passage. Inspected the 375 and 1360 px captures. No horizontal overflow, script errors or CSP violations. The successful run deleted its synthetic account. |
| Offline `docker run` checks with no network and temporary memory mounts | The database entrypoint refused an existing cluster with no key and a stale key without a cluster. Verified the final API and SPA artifacts, absence of build trees and build runtimes, and read-only application directories. |
| `docker compose down` and `docker volume ls` | Only the verification containers and networks were removed. The test project's postgres-data, database-key and resume-data volumes remain private. They can include synthetic data from an earlier interrupted scenario. No volumes or databases were deleted. |

## Issues corrected

The first database network used Docker internal mode. The database passed its in-container probe while Windows could not reach the published port. A separate bridge with explicit loopback binding fixed that. The live servlet container also forwarded missing-CSRF denials to a protected error route, returning 401. Spring now sends the documented empty 403 directly. The replacement test initially reused a CSRF token after authentication and correctly received 403. It now follows the SPA's fresh-token flow for each write. The full replacement check then passed.

## Final clean regression

Repeated `pwsh -NoProfile -File scripts/regression.ps1` after the live CSRF change so all coverage data came from the same build. Exit code 0.

| Gate | Result |
| --- | --- |
| Maven clean verify, native PostgreSQL and pgvector with the approved offline model | 60 Java tests passed, including 27 unit, 25 native integration and 8 vector tests. No errors, failures or skips. The live native HTTP assertion verified a missing CSRF token returns an empty 403. |
| Locked npm install, dependency tree, lint, Vitest and production build | Passed. All 64 tests passed. Frontend lines 90.93%, branches 83.02%, statements 89.21% and functions 90.03% using the gate's rounded totals. |
| Edge | 10 native journeys and one vector journey passed. No skips, failures or flaky results. The vector journey runs inside a Java test. The Compose verification is separate. |
| JaCoCo | Lines 97.03% (1,764/1,818), branches 82.16% (677/824). All 15 feature packages exceeded 90% lines. The 80% thresholds remain in force. |
| Dependency and secret checks | The offline advisory check found no matches among 181 Maven and 341 npm versions. Gitleaks passed for history, staged files and working sources. The additional staged pattern check matched only the deferred password file read in the Compose health probe. No credential value was embedded. Local documentation links and whitespace checks passed. |
| Cleanup | Zero remaining verification containers, test port listeners or local inference processes. The interactive project was left stopped. |

## Boundaries and next steps

The Compose stack supports local pgvector search. Optional generation remains in the native model launcher. Docker verification used synthetic data and an isolated project. The manual clipboard command was left unused. Verification read the synthetic code in memory. The advisory check covers Maven and npm inventories and does not assess operating system packages or image layers. Recovery from physical volume loss still requires a separate backup and restore drill. No cloud accounts, registry sign-in, remote Git, paid services, system changes or real email were used. Cost ₹0.

Milestone 11 covers GitHub and CI. External account access, repository creation and pushes require explicit authorization.

# Milestone 11 · GitHub and CI/CD

20 December 2026 · CareerOS 0.11.0

## Local implementation

[CareerOS CI](.github/workflows/ci.yml) runs on changes to main, pull requests into main and manual requests. It grants read-only contents access and pins checkout, Java and Node actions by commit. Standard Ubuntu runners use Maven and npm caches, job timeouts and superseded-run cancellation. No scheduled jobs, image pushes, public artifacts, deployment credentials or provider hooks were added.

The regression supports a test-only loopback chat fixture. It uses the normal generation and retrieval paths with controlled responses and checks the real provider request format. The offline model path remains available. The image job requires regression success. The release job outputs the verified SHA only when both jobs passed on the latest main revision. The [runbook](docs/CI.md) covers billing, permissions, diagnostics and the future deployment handoff.

## Verification

| Command or check | Result |
| --- | --- |
| `git status -sb`, `git remote`, `gh --version` and local authentication check | Started on clean main at f25b5ab, 11 local commits, no remote. Git 2.51.0.windows.1 and GitHub CLI 2.108.0. The CLI initially had no active login. |
| `pwsh -NoProfile -File scripts/test-ci.ps1` | Checked the actionlint 1.7.12 archive digest and linted the workflow. The release policy accepted both supported main events and rejected 16 cases including pull requests, stale or malformed SHAs and failed, cancelled, absent or skipped jobs. |
| `pwsh -NoProfile -File scripts/regression.ps1 -Fixture` | Passed 60 Java tests and 64 frontend tests. Playwright passed 10 native Edge journeys plus one vector journey nested inside a Java test. Verified controlled AI generation, pgvector retrieval, migration behavior, OpenAPI and authorization checks. Inspected mobile and desktop dashboards. |
| Coverage and advisory gates | JaCoCo 97.03% lines and 82.16% branches. Frontend 90.93% lines, 83.02% branches, 90.03% functions and 89.21% statements. All 80% gates passed. No advisory matches across 181 Maven and 341 npm versions in the fixture run. |
| `pwsh -NoProfile -File scripts/check-images.ps1` | All three Compose images built. Verified non-root users, health probes, read-only filesystems, dropped capabilities, no privilege escalation and loopback port restrictions. No registry publication. |
| Isolated Linux database check | Initialized a memory-backed SCRAM cluster inside the PostgreSQL image, started it with the Linux smoke options, connected over loopback, read a constant and stopped the isolated process. |
| Pre-publication review | Reviewed historical paths, additions, commit metadata and sensitive patterns without logging values. The history contains one configured author and committer identity. Apparent address and path matches were Java annotations and API routes. The existing history is preserved. |

## Authorization and boundaries

The owner approved one private main push and CI verification at ₹0 and confirmed paid usage is blocked by the absence of a valid payment method. The existing Git credential entry did not establish repository availability. After official browser sign-in, GitHub CLI verified the expected personal account and returned 404 for the requested name. Created an empty private repository, confirmed private visibility and Actions availability through the API and confirmed no refs using the authenticated Git transport. Connected origin over HTTPS. No credentials were put in the URL. No public visibility, licenses, paid services, system installation, cloud deployment or Git history changes are included. The [billing and workflow policy](docs/CI.md#access-and-cost-controls) documents the current free allowances. Future hosting providers require separate approval.

## Final pre-push checks

- Refreshed both public advisory archives via `scripts/prepare-checks.ps1`. Verified 7,365 Maven entries and 234,601 npm entries. The subsequent `scripts/regression.ps1` run with the approved offline model passed 60 Java tests, 64 frontend tests and 11 browser journeys. Coverage matched the fixture run. The refreshed audit returned zero matches for all 181 Maven and 341 npm versions.
- Parsed the PowerShell scripts and repeated workflow lint, 18 policy cases, local documentation link checks and `git diff --cached --check`. Gitleaks passed the local history, index and working tree. No private paths, credentials or user documents were identified for publication.
- Only the reviewed main branch was pushed. No remote tags, public release or hosting integrations were created.

## Hosted verification

The authorized first push of main matched the local commit. On the initial hosted run the Linux scanner returned success but ANSI formatting before the count prevented the completeness check from matching it. The regression job blocked both downstream jobs as designed. Reproduced the output with the pinned Linux scanner in an offline container, which counted all 12 commits. Disabled color, normalized ANSI sequences and added test cases that still reject absent, incorrect or ambiguous counts. The owner authorized CI fixes, reruns and recording the verification result on private main at ₹0.

The remediation commit `48e8601` passed GitHub Actions run `50585832197` on private main. The API confirmed the push event, matching branch head and all three successful jobs. The hosted regression checked 13 commits and 225 working paths, passed 60 Java tests, 64 frontend tests and 11 Chrome journeys, and matched the local line and branch coverage. OSV reported zero matches across 181 Maven and 341 npm package versions. The image job built and inspected backend, frontend and database. The release job confirmed the exact revision against current main. The initial failed run was `50585530678`.

Local test listeners, model processes and test containers stopped. The workflow authorizes a revision for future deployment and performs no provider deployment. Private branch protection was not enabled. No payment method, paid plan, billing change, licensing action, external model or paid service was used. The next milestone requires separate provider approval and a fresh eligibility review.

# Milestone 12 · Cloud services · 20 December 2026

## Authorized scope

The owner approved Supabase Free in Mumbai for a new CareerOS project and synthetic tests, the temporary-token fallback, Brevo Free sandbox checks only, and retention of the offline model and embeddings. The [cloud guide](docs/CLOUD.md) records the terms, limits and operating steps. No billing change, public deployment, GitHub operation, real mail delivery or external model call is included.

## Provider evidence

- `pwsh -NoProfile -File scripts/cloud/provision.ps1` verified the Free organization, created the dedicated Mumbai project, confirmed database TLS enforcement, selected the IPv4 shared session pooler and installed pgvector in the extensions schema. The login is restricted to application work. Project credentials are encrypted for the Windows user outside the repository. The temporary management token was never persisted.
- The initial create response did not yield a usable storage key. The retry looked up the existing named key instead of creating a duplicate. A Storage connection failed during bucket setup. Retried the bucket-only procedure using the saved project credential, checked the existing state first and verified a private, PDF-only 2 MiB bucket. A subsequent provider probe independently confirmed its settings.
- `pwsh -NoProfile -File scripts/cloud/verify.ps1` initially stopped at TLS because the default trust store could not authenticate the pooler. Retrieved the public Supabase Root 2021 CA, checked its identity and pinned its SHA-256 fingerprint for the operator probe. Retained verify-full and left system trust unchanged. The probe connected as the restricted role, checked schema denial for anonymous and authenticated API roles, exercised vector operations, migrated and validated V1–V10, compared a synthetic PDF with its private download, rejected anonymous access and removed the fixture.
- `pwsh -NoProfile -File scripts/check-brevo.ps1 -Simulate` passed three local payload checks without network traffic. The live application has no email transport. Production sign-up, recovery and confirmation flows that depend on delivery must remain unavailable pending separate approval and implementation.

## Local verification

- Focused Maven tests for CloudDatabaseTests, SupabaseObjectsTests and PgvectorCheck#cloudRoleMigratesAndHandlesPrivateStorage passed all five cases. The isolated pgvector scenario used the provisioning SQL, migrated ten versions, reapplied zero and verified transfer denial, rollover, rollback and deletion retries. Loopback HTTP tests rejected public buckets, redirects, overwrites and oversized downloads. Unconsented uploads failed before file processing.
- Fixed compilation of the manual verifier by exposing the configured datasource factory. The first complete regression attempt then stopped on a Settings load failure in the vector browser journey during a JVM thread starvation or clock leap warning. The test assertions and coverage thresholds were retained. The minimum suite counts increased to 65 Java and 65 frontend tests.
- `pwsh -NoProfile -File scripts/test-ci.ps1` passed workflow lint, scan count checks and 18 release policy cases. Inspected the rendered Settings screen at 375 and 1360 pixels. The consent text, controls and usage limits were legible at both widths.

- The clean `pwsh -NoProfile -File scripts/regression.ps1` rerun passed 31 unit tests, 25 PostgreSQL integration tests and 9 vector checks. All 65 frontend tests and 11 Edge journeys passed without skips or retries. The vector browser journey is included in the Java total. It exercised indexing, retrieval and coaching with the approved offline model. Inspected the mobile local search result as well.
- JaCoCo measured 96.96% line and 82.60% branch coverage. Every feature passed the 80% line gate. React coverage was 91.06% lines, 83.15% branches, 90.28% functions and 89.32% statements. OSV matched no advisories across 181 Maven and 341 npm versions in the local snapshots.
- Extended the manual CloudProbe, recompiled it with Java 21 against the Maven test classpath and reran `scripts/cloud/verify.ps1`. All ten migrations were current. Spring started on an ephemeral loopback address using prod, vector and cloud with the real restricted database login and private storage adapter. Health returned 200. Anonymous résumé and API documentation requests returned 401. The repeated private PDF check, anonymous denial and cleanup passed. The loopback service then stopped. No application was published.
- PowerShell syntax, relative documentation links and staged whitespace checks passed. Gitleaks checked the history, index and working files. A separate sensitive-pattern review of the staged additions found no credentials, personal addresses or machine-specific paths.

- `pwsh -NoProfile -File scripts/check-images.ps1` built the three images with anonymous Docker configuration. Non-root execution, restricted access and health probes passed for backend, frontend and database. No images were pushed. No test PostgreSQL containers, local inference processes or test listeners remained.

## Brevo provider verification

The first check stopped during authentication. The owner confirmed revocation of the previous key. The replacement was entered privately into the operator prompt. The credential was used only for this check and was never saved by CareerOS. The account endpoint confirmed Free eligibility and the sender lookup returned an active sender. Running `pwsh -NoProfile -File scripts/check-brevo.ps1` produced three successful [sandbox acknowledgements](https://developers.brevo.com/docs/using-sandbox-mode), one each for account verification, password reset and address confirmation. Each request used the drop header and a synthetic address under example.invalid. All returned HTTP 201 and a message ID. No real messages or codes were sent. This checks request acceptance only. The app has no live email transport or stored Brevo credentials.

Added bounded manual authentication retries and sanitized stage and HTTP status reporting. The [eight offline cases](scripts/test-brevo.ps1) cover cancellation, repeated authentication denial, retry recovery, paid plans, mixed plans, inactive senders, missing acknowledgements and success. Reran the local simulation and verified that neither it nor the offline cases modified the provider status file. The first inline CI wrapper check inherited a failure exit code from an expected rejection. Added explicit exit assertions and verified that `scripts/test-ci.ps1` now returns zero after workflow lint, scanner count checks, 18 release policy cases and all eight email checks.

## Final M12 verification

The new clean Java 21 build passed all 31 unit tests. Repeated `scripts/cloud/verify.ps1` with the freshly compiled probe. The verified TLS session, restricted schema, pgvector, all ten migrations, loopback production health, access controls, synthetic private PDF comparison, anonymous denial and fixture cleanup passed again.

The final `pwsh -NoProfile -File scripts/regression.ps1` run passed all gates. It completed 65 Java tests, 65 UI tests and 11 Edge journeys, including the nested pgvector test with the offline model. The isolated schema migrated from empty to V10 and a second pass applied nothing. The mobile and desktop Settings layouts remained readable. Coverage matched the figures above. OSV found no matching advisories in the snapshots for 181 Maven and 341 npm versions. Repeated `scripts/check-images.ps1` and confirmed the three non-root images and their restricted configurations. No temporary test listeners, model processes, pgvector test containers or private setup prompts remained. The final review covered staged changes, personal data patterns, Gitleaks, PowerShell parsing and local documentation links.

## M12 outcome

Complete within the approved scope of Supabase Free, offline AI and Brevo sandbox validation. No real email was sent, no paid service was activated and no new remote Git operation or application deployment was performed. Revoke temporary setup credentials in their respective dashboards after use. The next milestone requires separate hosting authorization and a review of current free limits. Live email delivery requires its own approval, implementation and testing.

# Milestone 13 · Personal demo deployment · 20–21 December 2026

**Complete for the authorized personal demo.** The [frontend](https://careeros-d6a1554b86.vercel.app), [system status](https://careeros-d6a1554b86.vercel.app/status) and [backend health](https://careeros-api-bwsk.onrender.com/actuator/health) were verified on 21 December. Both hosts use the application revision `36ffefc`. The verification record and operator scripts follow that deployment.

The owner authorized reviewed private GitHub pushes and CI with paid usage blocked, one Render Free Docker web service in Singapore with no payment method, Vercel Hobby for personal non-commercial use, and synthetic checks against the dedicated Supabase project. No live mail, billing change or external generation is included.

The private repository and base commit matched the local tracking branch. The first release candidate adds Vite demo mode, a longer wake-up window, a port-aware Docker probe and static packaging for same-origin routing. Ran frontend lint, all 65 UI tests, the Vite demo build, package validation, a rejected off-domain API destination and the local workflow checks. These passed.

## Hosted CI and deployment preparation

Pushed only the approved private main branch through commit `36ffefc`. GitHub Actions run `50625761173` passed Regression and security, Compose image builds and Verify release commit. The regression reported 65 Java tests, 65 frontend tests and 11 browser journeys including the vector journey nested in Java. Java lines and branches reached 96.96% and 82.60%. UI lines and branches reached 91.10% and 82.15%. OSV checked 181 Maven and 341 npm package versions without a matching advisory. No release tags, images, credentials or provider tokens were published.

The operator gate matched current private main. `pwsh -NoProfile -File scripts/cloud/test-release.ps1` passed ten offline decisions including stale main, wrong SHA, public visibility, missing or unsuccessful jobs and ineligible events. `pwsh -NoProfile -File scripts/cloud/verify-live.ps1 -CompileOnly` compiled the Java operator probe and checked the browser module. A local Edge session against Vite preview opened the home, login, registration and recovery routes at 375 and 1360 pixels without overflow. Login inputs were present and email-dependent forms were absent. Reviewed the mobile home page and desktop sign-in screen visually. These checks are independent of the live provider checks.

The local `mvn -B -ntp -o -f backend/pom.xml verify` run passed all 31 unit tests on 0.13.0. Started `scripts/cloud/verify.ps1` with the Render JVM flags, including the 220 MiB maximum heap and one active JVM processor. The local server passed the Supabase TLS, schema, pgvector, migration, health, access control, private document round trip, anonymous denial and fixture cleanup checks. This exercise does not simulate Render networking, enforced memory limits or cold starts.

## Render provisioning and recovery

The creation API rejected the private repository URL with HTTP 400, including the HTTPS clone form. The owner approved the dashboard Git Provider picker. Replaced automatic provisioning with a configuration-only path. When two matching services became visible, the operator stopped until the owner selected one by its dashboard link. The selected service passed the owner, repository, branch, Free plan, Singapore region, Docker paths, manual deployment and health path checks. The other service was left untouched.

The configuration check found an unexpected variable. Paused at the owner's request, then confirmed the identified `career` variable is unused by the application and Dockerfile. Preserved it while adding the trusted database CA and ten settings individually. Ran `pwsh -NoProfile -File scripts/cloud/render.ps1` with private input and monitored the deployment of the verified commit.

Reran the release tests with 10 GitHub and 17 Render decisions, including rejection of paid compute, disks, the wrong repository and invalid Docker paths. Simulated two-service selection, settings preservation, a pinned deployment and Vercel static publication with mocked provider responses. The staged and working tree secret checks, history scan, local documentation links and PowerShell syntax checks passed.

## Render live verification

Render reported the deployment of `36ffefcb5ac3b297da3aa7345bd615688207752e` live on Free compute in Singapore. HTTPS requests to the [health endpoint](https://careeros-api-bwsk.onrender.com/actuator/health) returned HTTP 200. PowerShell's initial web response contained bytes, so the JSON check was repeated with `Invoke-RestMethod` and confirmed `UP`. Unauthenticated requests to `/api/v1/me`, `/v3/api-docs` and `/actuator/env` all returned 401. The CSRF endpoint returned 200 with development delivery disabled. The demo build and static allowlist check passed. Adjusted the live harness to handle the logout controller's empty response before checking that access is denied.

## Vercel Hobby and live journey

Ran `pwsh -NoProfile -File scripts/cloud/vercel.ps1`. It confirmed Render health, ran `npm.cmd --prefix frontend run build -- --mode demo`, checked Vercel Hobby and private main, and uploaded only the allowlisted bundle and routing configuration. The public home, login route, CSRF endpoint and health proxy returned 200. The protected profile returned 401.

Ran `pwsh -NoProfile -File scripts/cloud/verify-live.ps1` successfully against both public origins. The entry scripts and styles matched the local release byte for byte. Direct and proxied health, anonymous restrictions, cross-origin denial, CSRF rejection, login, secure refresh cookie, role restrictions, storage consent, application persistence, PDF bytes and local vector search passed. Edge confirmed the status page, sign-in, deep linking, refresh, search and logout. Inspected both 375 and 1360 pixel screenshots. Results and controls fit without horizontal overflow. The probe removed its temporary user and confirmed its PDF deletion queue drained.

Only synthetic data was used. No real email, cloud generation, trial, upgrade or paid service was activated. Registration and recovery are unavailable. No persistent demo login was created. An idle backend can delay the first request. Revoke temporary host tokens in the provider dashboards, leaving runtime database and Storage credentials in place. Review the second Render match separately. Milestone 14 covers the operational handoff.
