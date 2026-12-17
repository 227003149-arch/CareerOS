# Reading the first vertical slice

1. Start with frontend/src/main.jsx and pages/Status.jsx. Follow the pending state through useEffect, the cleanup guard, Axios timeout and retry. Why can a 200 response still mean failure?
2. Read vite.config.js and services/health.js. Trace the same-origin browser request. Why does a development proxy avoid a permissive CORS rule?
3. Read CareerOsApplication and SecurityConfig. @SpringBootApplication starts scanning. @Bean registers the filter chain. Actuator supplies the health endpoint. Why deny unknown routes?
4. Compare application-local.properties with application-prod.properties. Find the datasource and Flyway settings. Read V1 and scripts/check.sql. Why does a unique index prevent races that a pre-insert lookup cannot?
5. Compare MockMvc access tests, mocked Axios tests and Playwright against a live database. Read scripts/smoke.ps1 to see how random credentials and separate ports isolate the run. What does each layer miss?
6. Follow the ER diagram and planned authentication flow. Explain why ownership checks must also apply to vector retrieval and why deleting a resume must invalidate embeddings. Later study container health dependencies and CI promotion gates as they land.

## Identity walkthrough

Follow Auth.jsx → services/account.js → SecurityConfig → AuthController → IdentityService → IdentityStore. Compare the cookie with the short-lived bearer credential. Trace a replay through refresh and ask why throwing a transaction exception before revocation commits would be dangerous. Then read IdentityIT, the profile ownership query and the browser recovery test. Explain why the database uniqueness constraint is necessary even if the form checks availability.
