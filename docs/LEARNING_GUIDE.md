# Reading the first vertical slice

1. Start with frontend/src/main.jsx and pages/Status.jsx. Follow the pending state through useEffect, the cleanup guard, Axios timeout and retry. Why can a 200 response still mean failure?
2. Read vite.config.js and services/health.js. Trace the same-origin browser request. Why does a development proxy avoid a permissive CORS rule?
3. Read CareerOsApplication and SecurityConfig. @SpringBootApplication starts scanning. @Bean registers the filter chain. Actuator supplies the health endpoint. Why deny unknown routes?
4. Compare application-local.properties with application-prod.properties. Find the datasource and Flyway settings. Read V1 and scripts/check.sql. Why does a unique index prevent races that a pre-insert lookup cannot?
5. Compare MockMvc access tests, mocked Axios tests and Playwright against a live database. Read scripts/smoke.ps1 to see how random credentials and separate ports isolate the run. What does each layer miss?
6. Follow the ER diagram and planned authentication flow. Explain why ownership checks must also apply to vector retrieval and why deleting a resume must invalidate embeddings. Study the M10 container health dependencies below and review CI promotion gates when they land.

## Core backend walkthrough

1. Open docs/CORE_API.md, then compare ApplicationController, ApplicationService and JobApplication. Why should a status-only PATCH serialize against simultaneous edits? Follow the flush and history insert to understand the transaction.
2. Read V3 and CoreIT. Find the two-column foreign keys and compare an unauthorized lookup with a direct database constraint violation. Why are both defenses useful?
3. Trace InterviewRepository through the calendar bounds. Compare an instant with a goal deadline. Review how SkillService derives learning state and GoalService rounds completion.
4. Trace a PDF from ResumeController to PrivateFiles and back through DownloadLinks. Study rollback, cleanup retries, per-user quota serialization and the reason to check ownership after verifying a signature.
5. Compare V4, DashboardRepository and NotificationRepository. What happens if the user refreshes twice or reschedules a meeting? Why does a sleeping backend need a separate delivery plan?
6. Compare CoreIT with frontend/tests/core-api.spec.js. MockMvc checks contracts inside Spring. The Playwright HTTP test exercises real network requests, Vite, token authentication, multipart limits and PostgreSQL together.

## Identity walkthrough

Follow Auth.jsx → services/account.js → SecurityConfig → AuthController → IdentityService → IdentityStore. Compare the cookie with the short-lived bearer credential. Trace a replay through refresh and ask why throwing a transaction exception before revocation commits would be dangerous. Then read IdentityIT, the profile ownership query and the browser recovery test. Explain why the database uniqueness constraint is necessary even if the form checks availability.

## Milestone 4 · Follow a dashboard interaction

1. Start with frontend/src/main.jsx and layouts/Shell.jsx. Follow the private route from /me to Outlet. Compare a failed identity request with a missing application. Why must the API check ownership independently?
2. In context/Workspace.jsx, trace a stage change from Applications.jsx to the authenticated client and back to each board column. Why ignore a late response when a filter changes?
3. Compare components/Editor.jsx and utils/workspace.js with [the JSON contracts](CORE_API.md). Try editing one optional field, then clearing it. How do the browser and backend handle null, a number and a list?
4. Read Trackers.jsx and monthRange. Compare a local interview time with an application deadline. Why can treating a date-only deadline as UTC midnight move it to the previous day?
5. Open Dashboard.jsx. Compare the Recharts series with its text view and the V4 activity projection. Explain why the code loads the chart bundle only for the dashboard.
6. Read tests/workspace.test.jsx and tests/workspace.spec.js. The first controls service responses to reproduce failures. The second exercises Edge, the proxy, Java and PostgreSQL together. Try tracing why a checkbox click and the persisted checked state are separate events.

## Milestone 5 · Trace one search

1. Read [the local AI guide](AI.md) and the Settings panel in frontend/src/components/LocalAI.jsx. Why do consent, storage readiness and generation availability need independent states?
2. Follow an index request from AiController to ResumeIndex and ResumeText. Find the owner filter, checksum, limits, redaction and passage splitting. Compare the data retained in V5 and V6. Why give a new grant a fresh UUID?
3. Read AiPolicy and AiRepository alongside PgvectorCheck.concurrentReservationsAndUtcRollover. Explain how two requests can race on a count and how the user lock and a short independent transaction prevent over-admission.
4. Read ModelProvider, SpringModels and AiGateway. Compare a transient failure, a timeout and a malformed JSON response. Identify when each is retried or charged. Explain why cancelling a Future cannot guarantee an external service stopped work.
5. Trace LocalEmbeddings and VectorRepository.nearest. Try “Java” and “JVM” against a document containing only the former. Explain cosine distance, collisions, exact word filtering and why a learned embedding would require reindexing.
6. Compare AiGatewayTests, CoreIT and PgvectorCheck. Distinguish a mocked ChatModel contract from a working local search and a live provider integration. Explain how to prove that removing a grant prevents a delayed result from being stored.

## M6 · Follow a coaching request

1. Start at [the coaching guide](COACH.md). Follow the résumé selector into CoachController, CoachService and ResumeText. Which checks precede text extraction and which happen again before saving?
2. Recalculate a score from Evidence.compare. Try JavaScript versus Java and compare missing skill evidence with missing keywords. Explain why a high score cannot predict an employer decision.
3. Follow an interview answer through Practice.answer. Replay the same revision and check the 409 response. Compare with the roadmap update transaction.
4. Follow a question from Spring AI embeddings into CareerRetrieval. Change a skill and ask again. Compare the new evidence with the prior saved turn. Inspect the unsupported-claim test in CoachingTests and trace the validation after generation.
5. Review PgvectorCheck and the Edge flow in workspace.spec.js. Check both migration histories, isolated accounts, consent revocation, saved progress and mobile layout.

## M7 · Trace recommendations and trust boundaries

1. Follow a manual job import from Jobs.jsx to JobService. Compare it with a shared batch from Jobicy. Locate the owner filter, one-hour reservation, timeout, attribution and availability checks.
2. Recalculate a recommendation using the [ranking table](DISCOVERY.md). Check that Java does not match JavaScript and two skill matches together still earn 35. Compare the dashboard list and the higher threshold for alerts.
3. Track the same saved job twice. Follow the user lock through ApplicationService, stage history and saved_jobs. Verify that no request reaches the employer.
4. Compare the fields returned by /me and the anonymous public card endpoint. Unpublish, then inspect a previous discussion. Trace hiding, deletion and the owner-only Mine view.
5. Inspect NetworkIT for role denial, moderation decisions, session revocation and notification preferences. Follow the Edge reviewer test from report submission to the audit record. Identify the synthetic fixture and explain why it is unavailable outside smoke.

## M8 · Trace an ownership decision

1. Read [the isolation matrix](ISOLATION.md). Follow a private bookmark from SecurityConfig through JobRepository to the two generated audience columns in V9. Which check stops an invalid write if the service is bypassed?
2. Open IsolationIT. Compare a member and an administrator reading the same foreign résumé. Trace why the admin reports route succeeds while the résumé stays private.
3. Compare the browser's session comparison with AccessTokens and the session lookup. Why does the browser also check the session ID if both tokens identify the same user?
4. Trace the changed PDF test in CoreIT and the deleted conversation test in PgvectorCheck. Locate the point before model usage is reserved.
5. Read WorkspaceExport before adding a field. Decide who needs the field and add a regression test for both included and excluded data.

## M9 · Diagnose a release gate

1. Compare backend/target/site/jacoco/index.html with frontend/coverage/index.html. Find one branch that lacks a test. What behavior would a useful test demonstrate?
2. Trace the JaCoCo agent in backend/pom.xml through the [regression sequence](REGRESSION.md). Why does a unit-only run fail the final check?
3. Find a transitive library in backend/target/bom.cdx.json. Identify the managed version and the direct dependency that brought it in. Compare the resolved version with the offline advisory result.
4. Explain why a clean Git diff alone misses earlier commits and untracked source. Keep all scanner findings private.

### Follow a framework upgrade

Start at backend/pom.xml and compare its managed versions with the generated inventory. Follow a request through GoalService.Step, then read CoreIT.skillsAndMilestones. Jackson 3 treats a missing primitive differently, so the optional flag has an explicit default. Compare that with the test for a numeric application status, which must still fail. Verify both cases before changing global JSON settings.

## M10 · Follow an upload through Docker

1. Read [the Compose guide](DOCKER.md). Trace a résumé upload from the browser through Nginx to the API. Identify which volume holds the bytes and which holds the owner, digest and chunks.
2. Compare the database health probe with a TCP connection test. Explain which one detects a missing extension or mismatched key.
3. Follow [the replacement check](../frontend/tests/compose.js). Explain how changing all three container IDs while retrieving the original PDF and passages demonstrates persistence. Why do old download URLs and access tokens fail even though the refresh session still works?
4. Compare the local and container runs. Identify the process that can read the private inbox and the one that serves static files.

## M11 · Trace a release candidate

1. Read [the workflow](../.github/workflows/ci.yml). Draw the job dependencies for a pull request and for a push to main. Which steps can read the GitHub token?
2. Compare the localhost chat fixture with the offline model. Explain why CI exercises the HTTP contract and evidence checks but cannot assess model quality.
3. Run [the policy tests](../scripts/test-ci.ps1). Trace what happens when a build succeeds but another commit reaches main before the release check.
4. Compare [the required jobs and billing controls](CI.md) with branch protection. Explain why an alert alone cannot guarantee zero spend.

## M12 · Follow a private document

1. Read the [cloud guide](CLOUD.md). Trace the authenticated upload through the consent check, PDF validation, PostgreSQL quota check and private bucket request. Which component has the project-wide key?
2. Compare the restricted role in [bootstrap.sql](../scripts/cloud/bootstrap.sql) with the application requirements. Explain why a session pooler and TLS hostname checks matter during migrations.
3. Read [the isolated database scenario](../backend/src/test/java/com/careeros/resume/CloudSchemaScenario.java). Trace a failed deletion and the next retry. Explain how a lost response after a successful upload can still leave an orphan.
4. Run `pwsh -NoProfile -File scripts/check-brevo.ps1 -Simulate`. Run `pwsh -NoProfile -File scripts/test-brevo.ps1` and inspect how a rejected key or a paid plan stops the check. Compare a local simulation, provider sandbox acceptance and actual inbox delivery. Which checks can run without an account?

## M13 · Trace a hosted request

1. Follow the [demo packaging script](../scripts/cloud/site.ps1) from the Vite build to the public browser. Explain why the UI needs no Supabase key.
2. Trace a signed-in request through the same-origin API rewrite, CSRF cookie, access token and private database schema. Compare a browser preflight from an unrelated site with a same-origin request.
3. Read the [deployment procedure](DEPLOYMENT.md). Explain what the release gate verifies, why the live SHA is checked again and how an idle service affects the first request.
4. Follow the [synthetic journey](../scripts/cloud/journey.mjs) and [cleanup](../scripts/cloud/DeploymentProbe.java). Which steps verify actual stored bytes, database persistence and authorization?
