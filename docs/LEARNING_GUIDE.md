# Reading the first vertical slice

1. Start with frontend/src/main.jsx and pages/Status.jsx. Follow the pending state through useEffect, the cleanup guard, Axios timeout and retry. Why can a 200 response still mean failure?
2. Read vite.config.js and services/health.js. Trace the same-origin browser request. Why does a development proxy avoid a permissive CORS rule?
3. Read CareerOsApplication and SecurityConfig. @SpringBootApplication starts scanning. @Bean registers the filter chain. Actuator supplies the health endpoint. Why deny unknown routes?
4. Compare application-local.properties with application-prod.properties. Find the datasource and Flyway settings. Read V1 and scripts/check.sql. Why does a unique index prevent races that a pre-insert lookup cannot?
5. Compare MockMvc access tests, mocked Axios tests and Playwright against a live database. Read scripts/smoke.ps1 to see how random credentials and separate ports isolate the run. What does each layer miss?
6. Follow the ER diagram and planned authentication flow. Explain why ownership checks must also apply to vector retrieval and why deleting a resume must invalidate embeddings. Later study container health dependencies and CI promotion gates as they land.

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
