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
