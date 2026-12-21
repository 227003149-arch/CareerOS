# Delivery checklist

- [x] M0 · Inspect development tools and resolve approved local setup issues.
- [x] M1 · Specify both releases, design database and architecture, create monorepo, configure profiles, verify builds and the live health path.
- [x] M2 · Local registration, verification, login, session rotation, password recovery, roles, profiles and ownership tests. Email delivery awaits provider approval.
- [x] M3 · Local core backend with [application, interview, skill, goal, résumé, dashboard and inbox APIs](docs/CORE_API.md), export and Flyway V3–V4.
- [x] M4 · Responsive landing page and core workspace connected to the local API. Verified dashboard, trackers, calendar, private résumés, inbox, settings and mobile workflows in Edge.
- [x] M5 · [Local Spring AI infrastructure](docs/AI.md), consent and usage controls, word-based résumé embeddings, pgvector search and Testcontainers verification. External generation remains disabled.
- [x] M6 · [Offline career coach](docs/COACH.md) with résumé review, ATS estimates, interview practice, skill gaps, roadmaps and cited chat.
- [x] M7 · [Job discovery, recommendations, community and moderation](docs/DISCOVERY.md), in-app alerts and admin dashboard. Email remains unconfigured.
- [x] M8 · [Security review and cross-module isolation](docs/ISOLATION.md), session protection, private exports, Flyway V9 and local regression checks.
- [x] M9 · [Full regression, coverage gates, dependency and secret checks](docs/REGRESSION.md). The approved Spring Boot 4, Spring Framework 7 and JUnit 6 migration passed the [local checks](REPORT.md).
- [x] M10 · [Non-root Compose services, pgvector and persistent storage](docs/DOCKER.md). Verified the synthetic application, session, résumé bytes and vector search across replacement of all three containers.
- [x] M11 · [GitHub Actions workflow, release policy and local verification tools](docs/CI.md).
- [x] M11 · Connect the authorized private GitHub repository and verify its visibility.
- [x] M11 · Hosted regression, security, Compose builds and release verification passed on private main. See [verification evidence](REPORT.md#hosted-verification).
- [x] M12 · Review [free service terms, privacy and quotas](docs/CLOUD.md). Obtain approval for Supabase Free in Mumbai and sandbox-only Brevo verification. Keep the offline model.
- [x] M12 · Verify restricted PostgreSQL, pgvector, Flyway and private PDF storage in the dedicated Supabase project.
- [x] M12 · Confirmed Brevo Free and an active sender. All three [sandbox validations](docs/CLOUD.md#email-sandbox) passed. Real delivery remains disabled.
- [x] M13 · Confirm personal demo authorization, review free terms and verify private main through GitHub Actions.
- [x] M13 · Deploy the backend to Render Free and verify HTTPS health and anonymous restrictions.
- [x] M13 · Publish the Vercel Hobby frontend and verify [the live journeys](docs/DEPLOYMENT.md) and synthetic cleanup.
- [ ] M14 · Regression, operational runbooks and final delivery.

The approved anonymous Jobicy feed refreshes only on request. Future improvements include automated restore drills and measured search indexing once representative data is available.
