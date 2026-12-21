# CareerOS

A career workspace for job seekers. Milestone 1 provides the working connection from a React status page to a Spring Boot API backed by PostgreSQL. The status button checks the real service. Milestone 2 adds local registration, verification, session management, password recovery and private profiles. Milestone 3 adds the [core REST API](docs/CORE_API.md) for applications, interviews, skills, goals, private résumés, dashboard metrics and in-app notifications. Milestone 4 connects these records to a responsive workspace with light and dark themes. Milestone 5 adds opt-in local résumé search, consent and usage budgets. Milestone 6 adds a [private career coach](docs/COACH.md) with six workflows and optional offline generation. Milestone 7 adds [job discovery, matching, community and moderation](docs/DISCOVERY.md). Milestone 8 checks [session, file, AI and workspace isolation](docs/ISOLATION.md). Milestone 9 adds [repeatable regression and release gates](docs/REGRESSION.md). Milestone 10 adds [Docker Compose with persistent pgvector and private files](docs/DOCKER.md). Milestone 11 adds [GitHub Actions checks and a release gate](docs/CI.md). Milestone 12 adds [Supabase Free and sandbox-only email validation](docs/CLOUD.md). See [the roadmap](ROADMAP.md) for remaining work.

## Start with Docker on Windows

With Docker Desktop running Linux containers and PowerShell 7.4+, run this from the repository root.

```powershell
pwsh -NoProfile -File scripts/compose.ps1 up
```

Open [CareerOS](http://127.0.0.1:5173). Register with a synthetic address. Run `pwsh -NoProfile -File scripts/compose.ps1 code` to copy the local verification code privately, then clear the clipboard after use. Run `pwsh -NoProfile -File scripts/compose.ps1 stop` to stop the services and keep your data. See [ports, limits, storage and the recreation test](docs/DOCKER.md).

## Try a native account

After starting [both native processes](#run-interactively), open [Sign in](http://127.0.0.1:5173/login). See the [local verification walkthrough and API contract](docs/IDENTITY.md). Real email delivery is unconfigured. Use test addresses only. The local inbox defaults to ~/.careeros/outbox and can be overridden with CAREEROS_OUTBOX. Keep this private directory outside the repository and OneDrive.

## Explore the workspace

Open [the landing page](http://127.0.0.1:5173/) or [system status](http://127.0.0.1:5173/status). Sign in to open the [dashboard](http://127.0.0.1:5173/dashboard). Start with synthetic records.

1. Upload a sample PDF under **Résumés**. The first version becomes the default. Check its extracted text before linking it to an application.
2. Add an application, open its details and schedule an interview. Use the stage selector on a list row or board card to move it. The board scrolls horizontally and each column has its own pages.
3. Use **Interviews → Calendar** to edit a session in your browser’s time zone. Settings controls the time zone for deadline reminders and dashboard activity.
4. Record a skill and a goal. Check off a milestone and revisit the dashboard. Open **Notifications** to see current reminders and **Settings** to change categories.
5. Use the account menu for profile, export and sign-out. The public feedback form saves a text file on your device. It has no external destination.

6. Open **Job discovery** to import a job privately or request a shared batch from Jobicy. Open **Recommended** to see matching terms. Save and track a listing to create a SAVED application. No application is submitted.
7. Open **Community** to discuss career questions, report inappropriate content or manage an optional public profile. Choose alerts under **Settings**. Only existing ADMIN accounts see **Administration**.

## Local AI infrastructure

Read the [AI workflow, limits and API guide](docs/AI.md). **Settings → AI & local search** lets you review usage and allow or revoke local processing. The native setup needs no new system software. Indexing and search require a dedicated pgvector-capable database with the local,vector profiles. Open **Career coach** after allowing local processing. For generated suggestions, start the backend with the [local model launcher](docs/COACH.md). All AI processing stays local. The local embedding implementation matches words in the selected version.

## Quick verification on Windows

Use Java 21, Maven 3.9, Node 24 LTS, npm 11, PowerShell 7.4+, PostgreSQL 18 binaries and Edge. The Maven build supplies Spring Boot 4, Spring Framework 7 and JUnit 6. After upgrading from an earlier checkout, run the Maven build once with access to public Maven Central to populate the local cache before offline regression. From the repository root run these commands in PowerShell.

```powershell
mvn -f backend/pom.xml clean verify
Push-Location frontend
npm ci
npm run lint
npm test
npm run build
Pop-Location
pwsh -NoProfile -File scripts/smoke.ps1
```

After smoke exits, run `pwsh -NoProfile -File scripts/local-model.ps1 -Verify` to test all six workflows with the approved offline model. Use `pwsh -NoProfile -File scripts/verify-vector.ps1` to test vector mode without generation. It uses the local Docker Desktop Linux engine, isolated Testcontainers PostgreSQL with pgvector and an additional Edge journey. The first run needs public anonymous image downloads. See [test details](docs/AI.md).

If pwsh is unavailable on PATH, run the smoke script in a fresh PowerShell 7.4+ session. Override -PgBin for a different PostgreSQL bin folder. The script uses ports 15432, 18080 and 15173 on loopback. It creates a separate SCRAM cluster under backend/target, runs all *IT suites via Maven, checks SQL, health, access controls and OpenAPI, runs Playwright and stops its own servers. Use `pwsh -NoProfile -File scripts/smoke.ps1 -IntegrationOnly` for PostgreSQL tests without the browser phase. The next Maven clean clears generated test files. Do not run clean while testing. Reports are under backend/target/site/jacoco, frontend/coverage and frontend/test-results.

## Full regression and security checks

For the complete local run, follow the [regression guide](docs/REGRESSION.md). After caching dependencies and preparing the approved offline model, run the following in a fresh PowerShell process. The first script downloads public scanner releases and vulnerability snapshots anonymously. The second runs local checks. A nonzero exit blocks release even if the application tests pass.

```powershell
pwsh -NoProfile -File scripts/prepare-checks.ps1
pwsh -NoProfile -File scripts/regression.ps1
```

## Run interactively

Use a dedicated empty local database and a non-superuser owner. For a new setup, these commands prompt privately for passwords. Skip creation for an existing dedicated database. Do not target a shared or production database.

```powershell
createuser -U postgres -P careeros
createdb -U postgres -O careeros careeros
$env:DB_PASSWORD = Read-Host 'Local careeros role password' -MaskInput
mvn -f backend/pom.xml spring-boot:run
```

In another terminal run `cd frontend`, then `npm run dev`. Visit [the workspace](http://127.0.0.1:5173), [health](http://127.0.0.1:8080/actuator/health) or [local Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html). Stop each process with Ctrl+C and close the terminal to clear the process environment.

[.env.example](.env.example) documents process variables. The backend does not load dotenv files. Local defaults use DB_USER=careeros, DB_URL pointing to careeros on 5432, PORT=8080 and a matching Vite API_TARGET. Set these in the relevant shells when changing ports. Vite proxies health and /api/v1 requests. Set RESUME_DIRECTORY to an unsynced private local folder or use the default ~/.careeros/resumes. Files are stored separately from PostgreSQL. Back up both together. RESUME_QUOTA_BYTES defaults to 10 MiB per account. Leave secrets out of frontend settings. SPRING_PROFILES_ACTIVE=prod requires explicit database settings and disables docs. Flyway runs on startup.

## GitHub Actions

[CareerOS CI](.github/workflows/ci.yml) checks changes to main, including pull requests. The [CI guide](docs/CI.md) explains the controlled AI fixture, image checks, local reproduction, costs and release policy. Use `pwsh -NoProfile -File scripts/test-ci.ps1` to lint the workflow and test the policy. The release job can hand off a verified main commit. A hosting provider still needs separate approval.

## Cloud services

See the [cloud setup and verification guide](docs/CLOUD.md) for Supabase Free in Mumbai, the private PDF bucket, local AI and the Brevo sandbox. Local verification uses simulated providers and an isolated PostgreSQL database. Provider setup and live probes require separate authorization. See [the verification record](REPORT.md) for the current status.

## Delivery boundaries

Native and Compose execution are local. Provider deployment, public visibility and project licensing require separate approval. Jobicy is the only external job provider. Before deployment, verify provider terms and approval, provision TLS and secrets, route the SPA and API through a trusted origin, run migrations and gated CI, then check health and ownership in staging. See [architecture](ARCHITECTURE.md), [security](SECURITY.md) and [verification history](REPORT.md).

## Personal demo

[Open the personal demo](https://careeros-d6a1554b86.vercel.app) · [System status](https://careeros-d6a1554b86.vercel.app/status) · [API health](https://careeros-api-bwsk.onrender.com/actuator/health)

Only the landing, status and sign-in pages are intended for anonymous visitors. The synthetic verification account has been removed. Allow time for the backend to wake after inactivity.

See [deployment and live checks](docs/DEPLOYMENT.md) and [the verification record](REPORT.md) for provider status. The demo build uses sample data and test accounts only. Public registration and password recovery require separate approval for real email. Development and Compose builds keep their private development inbox.
